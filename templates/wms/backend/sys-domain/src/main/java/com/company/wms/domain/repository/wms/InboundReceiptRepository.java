package com.company.wms.domain.repository.wms;

import com.company.wms.domain.model.inbound.InboundReceipt;
import com.company.wms.domain.repository.DomainRepository;

import java.util.Optional;
import java.util.UUID;

public interface InboundReceiptRepository extends DomainRepository {
    Optional<InboundReceipt> findById(UUID id);

    void save(InboundReceipt receipt);
}
