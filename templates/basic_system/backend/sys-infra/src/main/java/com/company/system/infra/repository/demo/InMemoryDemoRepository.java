package com.company.system.infra.repository.demo;

import com.company.system.domain.model.demo.Demo;
import com.company.system.domain.repository.demo.DemoRepository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 第一版使用内存实现，后续替换为数据库实现。 */
public final class InMemoryDemoRepository implements DemoRepository {
    private final Map<UUID, Demo> demos = new ConcurrentHashMap<>();

    @Override
    public Optional<Demo> findById(UUID id) {
        return Optional.ofNullable(demos.get(id));
    }

    @Override
    public void save(Demo demo) {
        demos.put(demo.id(), demo);
    }
}
