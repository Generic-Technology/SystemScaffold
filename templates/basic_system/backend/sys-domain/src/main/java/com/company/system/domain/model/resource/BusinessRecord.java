package com.company.system.domain.model.resource;

import com.company.system.domain.model.DomainAggregateRoot;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** 生成的聚合保留各自的类型化业务字段，归属信息由服务端确定。 */
public interface BusinessRecord extends DomainAggregateRoot<UUID> {
    UUID ownerId();
    UUID departmentId();
    Instant updatedAt();
    Map<String, Object> values();
}
