package com.company.wms.application.service.wms.impl;

import com.company.wms.application.service.wms.InboundApplicationService;
import com.company.wms.application.service.wms.ReceiveInboundCommand;
import com.company.wms.application.service.wms.ReceiveInboundResult;
import com.company.wms.domain.model.inbound.InboundReceipt;
import com.company.wms.domain.model.inventory.Inventory;
import com.company.wms.domain.repository.wms.InboundReceiptRepository;
import com.company.wms.domain.repository.wms.InventoryRepository;

import java.util.UUID;

public final class InboundApplicationServiceImpl implements InboundApplicationService {
    private final InboundReceiptRepository inboundReceiptRepository;
    private final InventoryRepository inventoryRepository;

    public InboundApplicationServiceImpl(InboundReceiptRepository inboundReceiptRepository,
                                         InventoryRepository inventoryRepository) {
        this.inboundReceiptRepository = inboundReceiptRepository;
        this.inventoryRepository = inventoryRepository;
    }

    @Override
    public ReceiveInboundResult receive(ReceiveInboundCommand command) {
        InboundReceipt receipt = InboundReceipt.create(command.receiptId(), command.warehouseId());
        for (var line : command.lines()) {
            receipt.addLine(line.locationId(), line.skuCode(), line.quantity());
            Inventory inventory = inventoryRepository
                    .findByWarehouseLocationAndSku(command.warehouseId(), line.locationId(), line.skuCode())
                    .orElseGet(() -> Inventory.create(UUID.randomUUID(), command.warehouseId(),
                            line.locationId(), line.skuCode()));
            inventory.receive(line.quantity());
            inventoryRepository.save(inventory);
        }
        receipt.receive();
        inboundReceiptRepository.save(receipt);
        return new ReceiveInboundResult(receipt.id());
    }
}
