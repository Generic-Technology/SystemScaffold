package com.company.system.server.admin;

import com.company.system.api.admin.AdminApi;
import com.company.system.apiimpl.admin.AdminApiImpl;
import com.company.system.application.security.PasswordHasher;
import com.company.system.application.service.admin.AdminApplicationService;
import com.company.system.application.service.admin.impl.AdminApplicationServiceImpl;
import com.company.system.domain.repository.admin.AdminRepository;
import com.company.system.infra.repository.admin.JdbcAdminRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration(proxyBeanMethods = false)
public class AdminConfiguration {
    @Bean
    AdminRepository adminRepository(JdbcTemplate jdbc, PlatformTransactionManager transactions) {
        return new JdbcAdminRepository(jdbc, transactions);
    }

    @Bean
    AdminApplicationService adminApplicationService(AdminRepository repository, PasswordHasher hasher) {
        return new AdminApplicationServiceImpl(repository, hasher);
    }

    @Bean
    AdminApi adminApi(AdminApplicationService service) {
        return new AdminApiImpl(service);
    }
}
