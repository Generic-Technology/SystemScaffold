package com.company.system.apiimpl.demo;

import com.company.system.api.demo.*;
import com.company.system.application.service.demo.*;

public final class DemoApiImpl implements DemoApi {
    private final DemoApplicationService service;

    public DemoApiImpl(DemoApplicationService service) {
        this.service = service;
    }

    @Override
    public DemoResponse create(CreateDemoRequest request) {
        return response(service.create(new CreateDemoCommand(change(request.fields()))));
    }

    @Override
    public DemoResponse get(GetDemoRequest request) {
        return response(service.get(new GetDemoQuery(request.demoId())));
    }

    @Override
    public ListDemosResponse list(ListDemosRequest request) {
        var items = service.list(new ListDemosQuery()).items();
        return new ListDemosResponse(items.stream().map(DemoApiImpl::response).toList());
    }

    @Override
    public DemoResponse update(UpdateDemoRequest request) {
        return response(service.update(new UpdateDemoCommand(request.demoId(), change(request.fields()))));
    }

    @Override
    public DeleteDemoResponse delete(DeleteDemoRequest request) {
        return new DeleteDemoResponse(service.delete(new DeleteDemoCommand(request.demoId())).id());
    }

    private static DemoChange change(DemoFields fields) {
        return new DemoChange(fields.name(), fields.description(), fields.cost(), fields.profit(),
                fields.costSupplied(), fields.profitSupplied());
    }

    private static DemoResponse response(DemoResult result) {
        return new DemoResponse(result.id(), result.ownerId(), result.departmentId(), result.name(), result.description(),
                result.cost(), result.profit(), result.updatedAt(), result.editable(), result.deletable(),
                result.costVisible(), result.profitVisible());
    }
}
