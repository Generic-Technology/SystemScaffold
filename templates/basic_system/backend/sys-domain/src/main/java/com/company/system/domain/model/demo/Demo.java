package com.company.system.domain.model.demo;

import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.DomainAggregateRoot;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

/** 示例聚合。创建、修改和从持久层还原时都遵守相同的字段约束。 */
public record Demo(UUID id, String name, String description, Instant updatedAt) implements DomainAggregateRoot<UUID> {
    public Demo {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(updatedAt, "updatedAt");
        name = name == null ? "" : name.strip();
        description = description == null ? "" : description;
        if (name.isEmpty() || name.length() > 80) {
            throw new DomainException("名称须为 1 到 80 个字符");
        }
        if (description.length() > 500) {
            throw new DomainException("描述不能超过 500 个字符");
        }
        if (name.indexOf('\0') >= 0 || description.indexOf('\0') >= 0) {
            throw new DomainException("名称或描述中含有无效字符");
        }
    }

    public static Demo create(UUID id, String name, String description) {
        // PostgreSQL timestamptz 精度为微秒，写入前对齐以保证响应和回读结果一致。
        return new Demo(id, name, description, Instant.now().truncatedTo(ChronoUnit.MICROS));
    }
}
