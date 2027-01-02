package com.company.system.domain.repository.admin;

import com.company.system.domain.model.admin.Directory;
import com.company.system.domain.model.admin.Directory.*;
import com.company.system.domain.repository.DomainRepository;

import java.util.UUID;

public interface AdminRepository extends DomainRepository {
    Directory directory();

    UUID renameOrganization(String name);

    void saveDepartment(Department department, boolean create);

    void savePosition(Position position, boolean create);

    /** 用户、角色关联、密码和会话撤销在同一事务内提交。 */
    void saveUser(User user, boolean create, String newPasswordHash);

    /** 角色、权限和部门范围在同一事务内提交。 */
    void saveRole(Role role, boolean create);
}
