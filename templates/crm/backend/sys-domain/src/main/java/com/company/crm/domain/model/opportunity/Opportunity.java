package com.company.crm.domain.model.opportunity;

import com.company.crm.domain.model.DomainAggregateRoot;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** 商机聚合根，约束销售阶段的单向推进。 */
public final class Opportunity implements DomainAggregateRoot<UUID> {
    public enum Stage { LEAD, QUALIFIED, PROPOSAL, WON, LOST }

    private final UUID id;
    private final String code;
    private final UUID customerId;
    private final String name;
    private final BigDecimal expectedAmount;
    private final LocalDate expectedCloseDate;
    private Stage stage = Stage.LEAD;

    private Opportunity(UUID id, String code, UUID customerId, String name,
                        BigDecimal expectedAmount, LocalDate expectedCloseDate) {
        this.id = Objects.requireNonNull(id, "id");
        this.code = requireText(code, "code");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.name = requireText(name, "name");
        this.expectedAmount = Objects.requireNonNull(expectedAmount, "expectedAmount");
        if (expectedAmount.signum() < 0) {
            throw new IllegalArgumentException("expectedAmount must not be negative");
        }
        this.expectedCloseDate = Objects.requireNonNull(expectedCloseDate, "expectedCloseDate");
    }

    public static Opportunity create(UUID id, String code, UUID customerId, String name,
                                     BigDecimal expectedAmount, LocalDate expectedCloseDate) {
        return new Opportunity(id, code, customerId, name, expectedAmount, expectedCloseDate);
    }

    @Override
    public UUID id() {
        return id;
    }

    public String code() {
        return code;
    }

    public UUID customerId() {
        return customerId;
    }

    public String name() {
        return name;
    }

    public BigDecimal expectedAmount() {
        return expectedAmount;
    }

    public LocalDate expectedCloseDate() {
        return expectedCloseDate;
    }

    public Stage stage() {
        return stage;
    }

    public void moveTo(Stage target) {
        Objects.requireNonNull(target, "target");
        if (stage == Stage.WON || stage == Stage.LOST) {
            throw new IllegalStateException("closed opportunity cannot change stage");
        }
        if (target == Stage.LOST) {
            stage = target;
            return;
        }
        if (target.ordinal() != stage.ordinal() + 1 || target == Stage.LOST) {
            throw new IllegalArgumentException("stage must advance one step from " + stage + " to " + target);
        }
        stage = target;
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }
}
