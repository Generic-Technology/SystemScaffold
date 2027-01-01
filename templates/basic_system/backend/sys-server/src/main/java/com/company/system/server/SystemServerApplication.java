package com.company.system.server;

import com.company.system.api.demo.DemoApi;
import com.company.system.apiimpl.demo.DemoApiImpl;
import com.company.system.application.service.demo.DemoApplicationService;
import com.company.system.application.service.demo.impl.DemoApplicationServiceImpl;
import com.company.system.domain.repository.demo.DemoRepository;
import com.company.system.infra.repository.demo.DemoMapper;
import com.company.system.infra.repository.demo.MyBatisDemoRepository;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication(scanBasePackages = "com.company.system")
@MapperScan(basePackages = "com.company.system.infra", annotationClass = Mapper.class)
public class SystemServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(SystemServerApplication.class, args);
    }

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
