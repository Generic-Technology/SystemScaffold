package com.company.wms.api.wms;

import com.company.wms.api.ApiRequest;

import java.util.UUID;

public record ShipOutboundRequest(UUID outboundId) implements ApiRequest {
}
