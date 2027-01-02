package com.company.system.application.service.demo;

import java.math.BigDecimal;

public record DemoChange(String name, String description, BigDecimal cost, BigDecimal profit,
                         boolean costSupplied, boolean profitSupplied) {
    public DemoChange {
        // 非 HTTP 调用者也不能用 false 绕过金额授权。
        costSupplied = costSupplied || cost != null;
        profitSupplied = profitSupplied || profit != null;
    }
}
