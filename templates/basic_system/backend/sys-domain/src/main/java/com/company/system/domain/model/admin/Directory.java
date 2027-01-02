package com.company.system.domain.model.admin;

import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.DomainEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 单企业组织目录。凭据和会话不进入目录模型。 */
public record Directory(Organization organization, List<Department> departments, List<Position> positions,
                        List<User> users, List<Role> roles) {
    public record Organization(UUID id, String name) implements DomainEntity<UUID> {
        public Organization {
            name = requiredName(name);
        }
    }

    public record Department(UUID id, String name, UUID parentId) implements DomainEntity<UUID> {
        public Department {
            name = requiredName(name);
        }

        /** 在写入事务内检查目标父链，避免两个并发移动各自通过校验后形成环。 */
        public void checkParent(List<Department> departments) {
            var parents = new HashMap<UUID, UUID>();
            for (var item : departments) parents.put(item.id(), item.parentId());
            var seen = new HashSet<UUID>();
            seen.add(id);
            for (UUID next = parentId; next != null; next = parents.get(next)) {
                if (!seen.add(next)) throw new DomainException("上级部门不能是本部门或下级部门");
                if (!parents.containsKey(next)) throw new DomainException("上级部门不存在");
            }
        }
    }

    public record Position(UUID id, String name, UUID departmentId) implements DomainEntity<UUID> {
        public Position {
            name = requiredName(name);
            if (departmentId == null) throw new DomainException("请选择岗位所属部门");
        }
    }

    public record User(UUID id, String username, String displayName, UUID departmentId, UUID positionId,
                       boolean enabled, List<UUID> roleIds, boolean builtIn) implements DomainEntity<UUID> {
        public User {
            if (username == null || !username.matches("[a-z][a-z0-9._-]{0,63}")) {
                throw new DomainException("账号须以小写字母开头，仅支持小写字母、数字、点、下划线和连字符，最多 64 个字符");
            }
            displayName = requiredName(displayName);
            if (departmentId == null) throw new DomainException("请选择用户所属部门");
            roleIds = distinctList(roleIds, "角色");
        }
    }

    public record Role(UUID id, String name, String scope, List<UUID> departmentIds,
                       List<String> permissions, boolean builtIn) implements DomainEntity<UUID> {
        public Role {
            name = requiredName(name);
            if (scope == null || !Set.of("ALL", "DEPARTMENT", "SELF", "CUSTOM").contains(scope)) {
                throw new DomainException("数据范围无效");
            }
            departmentIds = distinctList(departmentIds, "部门");
            permissions = distinctList(permissions, "权限");
            if (scope.equals("CUSTOM") && departmentIds.isEmpty()) {
                throw new DomainException("自定义范围至少选择一个部门");
            }
            if (!scope.equals("CUSTOM") && !departmentIds.isEmpty()) {
                throw new DomainException("仅自定义范围支持指定部门");
            }
        }
    }

    public static String requiredName(String value) {
        String name = value == null ? "" : value.strip();
        if (name.isEmpty() || name.length() > 80 || name.chars().anyMatch(Character::isISOControl)) {
            throw new DomainException("名称须为 1 到 80 个字符，且不能包含控制字符");
        }
        return name;
    }

    private static <T> List<T> distinctList(List<T> values, String label) {
        if (values == null || values.stream().anyMatch(item -> item == null)
                || new HashSet<>(values).size() != values.size()) {
            throw new DomainException(label + "列表缺失、包含空值或重复项");
        }
        return List.copyOf(values);
    }
}
