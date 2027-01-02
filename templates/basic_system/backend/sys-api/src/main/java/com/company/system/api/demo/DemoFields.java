package com.company.system.api.demo;

import java.math.BigDecimal;

/** 金额未提交时保持原值，明确提交 null 时请求清空。 */
public record DemoFields(String name, String description, BigDecimal cost, BigDecimal profit,
                         boolean costSupplied, boolean profitSupplied) {
}
