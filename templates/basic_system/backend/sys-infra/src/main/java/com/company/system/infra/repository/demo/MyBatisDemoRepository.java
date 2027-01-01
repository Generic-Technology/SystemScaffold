package com.company.system.infra.repository.demo;

import com.company.system.domain.model.demo.Demo;
import com.company.system.domain.repository.demo.DemoRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class MyBatisDemoRepository implements DemoRepository {
    private final DemoMapper mapper;

    public MyBatisDemoRepository(DemoMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<Demo> findById(UUID id) {
        return mapper.findById(id.toString()).map(MyBatisDemoRepository::toDemo);
    }

    @Override
    public List<Demo> findAll() {
        return mapper.findAll().stream().map(MyBatisDemoRepository::toDemo).toList();
    }

    @Override
    public void insert(Demo demo) {
        mapper.insert(toRow(demo));
    }

    @Override
    public boolean update(Demo demo) {
        return mapper.update(toRow(demo)) == 1;
    }

    @Override
    public boolean delete(UUID id) {
        return mapper.delete(id.toString()) == 1;
    }

    private static DemoMapper.Row toRow(Demo demo) {
        return new DemoMapper.Row(demo.id().toString(), demo.name(), demo.description(), demo.updatedAt());
    }

    private static Demo toDemo(DemoMapper.Row row) {
        return new Demo(UUID.fromString(row.id()), row.name(), row.description(), row.updatedAt());
    }
}
