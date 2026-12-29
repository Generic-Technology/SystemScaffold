package com.company.system.api.demo;

public interface DemoApi {
    CreateDemoResponse create(CreateDemoRequest request);

    GetDemoResponse get(GetDemoRequest request);
}
