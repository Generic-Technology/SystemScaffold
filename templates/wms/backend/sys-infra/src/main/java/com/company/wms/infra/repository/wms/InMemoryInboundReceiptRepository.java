package com.company.wms.infra.repository.wms;

import com.company.wms.domain.model.inbound.InboundReceipt;
import com.company.wms.domain.repository.wms.InboundReceiptRepository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryInboundReceiptRepository implements InboundReceiptRepository {
    private final Map<UUID, InboundReceipt> receipts = new ConcurrentHashMap<>();

    @Override
    public Optional<InboundReceipt> findById(UUID id) {
        return Optional.ofNullable(receipts.get(id));
    }

    @Override
    public void save(InboundReceipt receipt) {
        receipts.put(receipt.id(), receipt);
    }
}
