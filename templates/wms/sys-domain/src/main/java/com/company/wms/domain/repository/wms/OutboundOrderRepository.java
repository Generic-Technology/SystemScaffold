package com.company.wms.domain.repository.wms;

import com.company.wms.domain.model.outbound.OutboundOrder;
import com.company.wms.domain.repository.DomainRepository;

import java.util.Optional;
import java.util.UUID;

public interface OutboundOrderRepository extends DomainRepository {
    Optional<OutboundOrder> findById(UUID id);

    void save(OutboundOrder order);
}
