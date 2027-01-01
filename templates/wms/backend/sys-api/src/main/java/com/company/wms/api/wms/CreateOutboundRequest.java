package com.company.wms.api.wms;

import com.company.wms.api.ApiRequest;

import java.util.List;
import java.util.UUID;

public record CreateOutboundRequest(UUID outboundId, UUID warehouseId, List<CreateOutboundLineRequest> lines)
        implements ApiRequest {
}
