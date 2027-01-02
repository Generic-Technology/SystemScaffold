package com.company.system.infra.repository.demo;

import com.company.system.domain.model.demo.Demo;
import com.company.system.domain.repository.demo.DemoRepository;
import com.company.system.domain.repository.demo.DemoScope;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class MyBatisDemoRepository implements DemoRepository {
    private final DemoMapper mapper;

    public MyBatisDemoRepository(DemoMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<Demo> findById(UUID id, DemoScope scope) {
        return mapper.findById(id.toString(), toScope(scope)).map(MyBatisDemoRepository::toDemo);
    }

    @Override
    public List<Demo> findAll(DemoScope scope) {
        return mapper.findAll(toScope(scope)).stream().map(MyBatisDemoRepository::toDemo).toList();
    }

    @Override
    public void insert(Demo demo) {
        mapper.insert(toRow(demo));
    }

    @Override
    public Optional<Demo> update(Demo demo, boolean writeCost, boolean writeProfit) {
        return mapper.update(toRow(demo), writeCost, writeProfit).map(MyBatisDemoRepository::toDemo);
    }

    @Override
    public boolean delete(Demo demo) {
        return mapper.delete(toRow(demo)) == 1;
    }

    private static DemoMapper.Scope toScope(DemoScope scope) {
        return new DemoMapper.Scope(scope.all(), scope.ownerId() == null ? null : scope.ownerId().toString(),
                scope.departmentIds().stream().map(UUID::toString).toList());
    }

    private static DemoMapper.Row toRow(Demo demo) {
        var content = demo.content();
        return new DemoMapper.Row(demo.id().toString(), demo.ownerId().toString(), demo.departmentId().toString(),
                content.name(), content.description(), content.cost(), content.profit(), demo.updatedAt());
    }

    private static Demo toDemo(DemoMapper.Row row) {
        return new Demo(UUID.fromString(row.id()), UUID.fromString(row.ownerId()), UUID.fromString(row.departmentId()),
                new Demo.Content(row.name(), row.description(), row.cost(), row.profit()), row.updatedAt());
    }
}
