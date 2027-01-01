package com.company.system.api.demo;

import com.company.system.api.Api;

public interface DemoApi extends Api {
    CreateDemoResponse create(CreateDemoRequest request);

    GetDemoResponse get(GetDemoRequest request);
}
