package com.company.wms.application.service.wms;

import com.company.wms.application.result.ApplicationResult;

import java.util.UUID;

public record ShipOutboundResult(UUID outboundId) implements ApplicationResult {
}
