package com.company.system.domain.repository.demo;

import java.util.Set;
import java.util.UUID;

/** 查询范围取本人和授权部门的并集。非全量且两者都为空时不返回记录。 */
public record DemoScope(boolean all, UUID ownerId, Set<UUID> departmentIds) {
    public DemoScope {
        departmentIds = Set.copyOf(departmentIds);
    }
}
