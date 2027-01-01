package com.company.wms.api.wms;

import com.company.wms.api.ApiRequest;

import java.util.List;
import java.util.UUID;

public record ReceiveInboundRequest(UUID receiptId, UUID warehouseId, List<ReceiveInboundLineRequest> lines)
        implements ApiRequest {
}
