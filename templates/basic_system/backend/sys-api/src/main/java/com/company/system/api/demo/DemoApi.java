package com.company.system.api.demo;

import com.company.system.api.Api;

public interface DemoApi extends Api {
    DemoResponse create(CreateDemoRequest request);

    DemoResponse get(GetDemoRequest request);

    ListDemosResponse list(ListDemosRequest request);

    DemoResponse update(UpdateDemoRequest request);

    DeleteDemoResponse delete(DeleteDemoRequest request);
}
