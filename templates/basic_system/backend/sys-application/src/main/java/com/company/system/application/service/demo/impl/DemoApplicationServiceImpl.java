package com.company.system.application.service.demo.impl;

import com.company.system.application.exception.ApplicationException;
import com.company.system.application.service.demo.CreateDemoCommand;
import com.company.system.application.service.demo.CreateDemoResult;
import com.company.system.application.service.demo.GetDemoQuery;
import com.company.system.application.service.demo.GetDemoResult;
import com.company.system.application.service.demo.DemoApplicationService;
import com.company.system.domain.model.demo.Demo;
import com.company.system.domain.repository.demo.DemoRepository;

public final class DemoApplicationServiceImpl implements DemoApplicationService {
    private final DemoRepository demoRepository;

    public DemoApplicationServiceImpl(DemoRepository demoRepository) {
        this.demoRepository = demoRepository;
    }

    @Override
    public CreateDemoResult create(CreateDemoCommand command) {
        Demo demo = Demo.create(command.demoId());
        demoRepository.save(demo);
        return new CreateDemoResult(demo.id());
    }

    @Override
    public GetDemoResult get(GetDemoQuery query) {
        Demo demo = demoRepository.findById(query.demoId())
                .orElseThrow(() -> new ApplicationException("demo not found: " + query.demoId()));
        return new GetDemoResult(demo.id(), demo.items().size());
    }
}
