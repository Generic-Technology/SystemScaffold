package com.company.system.application.service.demo;

import com.company.system.application.service.ApplicationService;

public interface DemoApplicationService extends ApplicationService {
    DemoResult create(CreateDemoCommand command);

    DemoResult get(GetDemoQuery query);

    ListDemosResult list(ListDemosQuery query);

    DemoResult update(UpdateDemoCommand command);

    DeleteDemoResult delete(DeleteDemoCommand command);
}
