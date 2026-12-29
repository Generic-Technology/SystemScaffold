package com.company.system.application.service.demo;

public interface DemoApplicationService {
    CreateDemoResult create(CreateDemoCommand command);

    GetDemoResult get(GetDemoQuery query);
}
