package com.company.wms.application.service.wms;

import com.company.wms.application.result.ApplicationResult;

import java.util.UUID;

public record CreateOutboundResult(UUID outboundId) implements ApplicationResult {
}
