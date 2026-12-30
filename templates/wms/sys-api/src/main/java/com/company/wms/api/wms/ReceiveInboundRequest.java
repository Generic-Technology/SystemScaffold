package com.company.wms.api.wms;

import java.util.List;
import java.util.UUID;

public record ReceiveInboundRequest(UUID receiptId, UUID warehouseId, List<ReceiveInboundLineRequest> lines) {
}
