package com.company.wms.api.wms;

import com.company.wms.api.ApiResponse;

import java.util.UUID;

public record ShipOutboundResponse(UUID outboundId) implements ApiResponse {
}
