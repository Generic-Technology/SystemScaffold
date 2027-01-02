package com.company.system.server.factory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

final class FactoryData {
    private FactoryData() {}

    record State(String stage, int progress, String assignee, LocalDate plannedOn, String approval, String issue) {}

    record Line(UUID id, UUID ownerId, UUID departmentId, String orderNo, String lineNo,
                String customerCode, String customerName, String productCode, String productName,
                int quantity, BigDecimal amount, String currency, LocalDate orderedOn, LocalDate dueOn,
                String source, int sourceRow, UUID batchId, Instant importedAt, int version, State state) {
        boolean shipped() { return state.stage().equals("出货"); }
    }

    record Usage(UUID lineId, BigDecimal perUnit, int sourceRow) {}

    record Material(UUID id, String code, String name, String unit, BigDecimal stock, BigDecimal reserved,
                    int leadDays, String source, int sourceRow, UUID batchId, List<Usage> usages) {}

    record Event(UUID id, UUID lineId, String orderNo, String lineNo, int version, String action,
                 String fromStage, String toStage, String actor, String note, Instant at,
                 String assignee, LocalDate plannedOn, int progress) {}
}
