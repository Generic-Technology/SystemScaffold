package com.company.system.server.factory;

import jakarta.servlet.MultipartConfigElement;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ImportConfig {
    @Bean
    MultipartConfigElement factoryUploadLimit() {
        return new MultipartConfigElement("", 2 * 1024 * 1024, 3 * 1024 * 1024, 0);
    }
}
