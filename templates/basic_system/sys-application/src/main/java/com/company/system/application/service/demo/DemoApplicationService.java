package com.company.system.application.service.demo;

import com.company.system.application.service.ApplicationService;

public interface DemoApplicationService extends ApplicationService {
    CreateDemoResult create(CreateDemoCommand command);

    GetDemoResult get(GetDemoQuery query);
}
