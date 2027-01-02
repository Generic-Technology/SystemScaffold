package com.company.system.domain.model.demo;

import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.DomainAggregateRoot;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

/** 归属在创建时确定，编辑只接受业务字段。 */
public record Demo(UUID id, UUID ownerId, UUID departmentId, Content content, Instant updatedAt)
        implements DomainAggregateRoot<UUID> {
    public Demo {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(departmentId, "departmentId");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    public record Content(String name, String description, BigDecimal cost, BigDecimal profit) {
        public Content {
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
            if (cost != null && cost.signum() < 0) {
                throw new DomainException("成本不能为负数");
            }
            cost = amount(cost);
            profit = amount(profit);
        }

        private static BigDecimal amount(BigDecimal value) {
            if (value == null) return null;
            value = value.stripTrailingZeros();
            if (value.scale() > 2 || (long) value.precision() - value.scale() > 14) {
                throw new DomainException("金额最多 14 位整数和 2 位小数");
            }
            return value.setScale(2);
        }
    }

    public static Demo create(UUID ownerId, UUID departmentId, Content content) {
        return new Demo(UUID.randomUUID(), ownerId, departmentId, content, now());
    }

    public Demo edit(Content content) {
        return new Demo(id, ownerId, departmentId, content, now());
    }

    private static Instant now() {
        // PostgreSQL timestamptz 精度为微秒，写入前对齐以保证响应和回读结果一致。
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
