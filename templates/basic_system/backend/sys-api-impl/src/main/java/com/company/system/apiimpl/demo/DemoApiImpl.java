package com.company.system.apiimpl.demo;

import com.company.system.api.demo.CreateDemoRequest;
import com.company.system.api.demo.CreateDemoResponse;
import com.company.system.api.demo.GetDemoRequest;
import com.company.system.api.demo.GetDemoResponse;
import com.company.system.api.demo.DemoApi;
import com.company.system.application.service.demo.CreateDemoCommand;
import com.company.system.application.service.demo.GetDemoQuery;
import com.company.system.application.service.demo.DemoApplicationService;

public final class DemoApiImpl implements DemoApi {
    private final DemoApplicationService demoApplicationService;

    public DemoApiImpl(DemoApplicationService demoApplicationService) {
        this.demoApplicationService = demoApplicationService;
    }

    @Override
    public CreateDemoResponse create(CreateDemoRequest request) {
        var result = demoApplicationService.create(new CreateDemoCommand(request.demoId()));
        return new CreateDemoResponse(result.demoId());
    }

    @Override
    public GetDemoResponse get(GetDemoRequest request) {
        var result = demoApplicationService.get(new GetDemoQuery(request.demoId()));
        return new GetDemoResponse(result.demoId(), result.itemCount());
    }
}
