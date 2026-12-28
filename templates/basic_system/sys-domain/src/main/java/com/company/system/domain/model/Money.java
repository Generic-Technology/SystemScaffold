package com.company.system.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

/** 多个业务可能复用的金额值对象示例。 */
public record Money(BigDecimal amount, String currency) implements DomainValueObject {
    public Money {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
    }
}
