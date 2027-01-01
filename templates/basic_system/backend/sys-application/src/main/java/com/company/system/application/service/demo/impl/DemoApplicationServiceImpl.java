package com.company.system.application.service.demo.impl;

import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.exception.NotFoundException;
import com.company.system.application.service.demo.*;
import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.demo.Demo;
import com.company.system.domain.repository.demo.DemoRepository;

import java.util.UUID;

public final class DemoApplicationServiceImpl implements DemoApplicationService {
    private final DemoRepository repository;

    public DemoApplicationServiceImpl(DemoRepository repository) {
        this.repository = repository;
    }

    @Override
    public DemoResult create(CreateDemoCommand command) {
        Demo demo = fromInput(UUID.randomUUID(), command.name(), command.description());
        repository.insert(demo);
        return result(demo);
    }

    @Override
    public DemoResult get(GetDemoQuery query) {
        return repository.findById(query.demoId()).map(DemoApplicationServiceImpl::result)
                .orElseThrow(DemoApplicationServiceImpl::notFound);
    }

    @Override
    public ListDemosResult list(ListDemosQuery query) {
        return new ListDemosResult(repository.findAll().stream().map(DemoApplicationServiceImpl::result).toList());
    }

    @Override
    public DemoResult update(UpdateDemoCommand command) {
        Demo demo = fromInput(command.demoId(), command.name(), command.description());
        // 使用受影响行数判断记录存在性，避免在查询与更新之间被删除。
        if (!repository.update(demo)) throw notFound();
        return result(demo);
    }

    @Override
    public DeleteDemoResult delete(DeleteDemoCommand command) {
        if (!repository.delete(command.demoId())) throw notFound();
        return new DeleteDemoResult(command.demoId());
    }

    // 仅将输入校验失败映射为用户错误，仓储读取异常不走此路径。
    private static Demo fromInput(UUID id, String name, String description) {
        try {
            return Demo.create(id, name, description);
        } catch (DomainException error) {
            throw new InvalidInputException(error.getMessage(), error);
        }
    }

    private static DemoResult result(Demo demo) {
        return new DemoResult(demo.id(), demo.name(), demo.description(), demo.updatedAt());
    }

    private static NotFoundException notFound() {
        return new NotFoundException("记录不存在或已删除");
    }
}
