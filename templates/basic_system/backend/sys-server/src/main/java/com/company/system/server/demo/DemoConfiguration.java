package com.company.system.server.demo;

import com.company.system.api.demo.DemoApi;
import com.company.system.apiimpl.demo.DemoApiImpl;
import com.company.system.application.service.demo.DemoApplicationService;
import com.company.system.application.service.demo.impl.DemoApplicationServiceImpl;
import com.company.system.domain.repository.demo.DemoRepository;
import com.company.system.infra.repository.demo.DemoMapper;
import com.company.system.infra.repository.demo.MyBatisDemoRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class DemoConfiguration {
    @Bean
    DemoRepository demoRepository(DemoMapper mapper) {
        return new MyBatisDemoRepository(mapper);
    }

    @Bean
    DemoApplicationService demoApplicationService(DemoRepository repository) {
        return new DemoApplicationServiceImpl(repository);
    }

    @Bean
    DemoApi demoApi(DemoApplicationService service) {
        return new DemoApiImpl(service);
    }
}
