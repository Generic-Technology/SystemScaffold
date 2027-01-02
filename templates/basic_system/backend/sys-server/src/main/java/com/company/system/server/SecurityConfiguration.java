package com.company.system.server;

import com.company.system.apiimpl.web.AccessInterceptor;
import com.company.system.application.security.IdentityStore;
import com.company.system.application.security.PasswordHasher;
import com.company.system.application.security.SessionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {
    @Bean
    @DependsOnDatabaseInitialization
    SessionService sessions(IdentityStore store, PasswordHasher hasher,
                            @Value("${app.admin.password:}") String password) {
        store.initialize(password);
        return new SessionService(store, hasher);
    }

    @Bean
    WebMvcConfigurer apiAccess(AccessInterceptor interceptor) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(interceptor).addPathPatterns("/api/**");
            }
        };
    }
}
