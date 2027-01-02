package com.company.system.application.service.demo.impl;

import com.company.system.application.exception.ForbiddenException;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.exception.NotFoundException;
import com.company.system.application.security.Actor;
import com.company.system.application.security.AuditTrail;
import com.company.system.application.security.CurrentActor;
import com.company.system.application.service.demo.*;
import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.demo.Demo;
import com.company.system.domain.repository.demo.DemoRepository;
import com.company.system.domain.repository.demo.DemoScope;

import java.util.UUID;

public final class DemoApplicationServiceImpl implements DemoApplicationService {
    private final DemoRepository repository;

    public DemoApplicationServiceImpl(DemoRepository repository) {
        this.repository = repository;
    }

    @Override
    public DemoResult create(CreateDemoCommand command) {
        Actor actor = CurrentActor.require("demo.create");
        require(actor, "demo.read", actor.id(), actor.departmentId());
        require(actor, "demo.create", actor.id(), actor.departmentId());
        checkAmounts(actor, command.change(), actor.id(), actor.departmentId());
        Demo demo = Demo.create(actor.id(), actor.departmentId(), fromInput(command.change()));
        repository.insert(demo);
        AuditTrail.change(demo.id(), "新增示例，提交字段 " + fields(command.change()));
        return result(actor, demo);
    }

    @Override
    public DemoResult get(GetDemoQuery query) {
        Actor actor = CurrentActor.require("demo.read");
        return result(actor, findVisible(actor, query.demoId()));
    }

    @Override
    public ListDemosResult list(ListDemosQuery query) {
        Actor actor = CurrentActor.require("demo.read");
        return new ListDemosResult(repository.findAll(readScope(actor)).stream()
                .map(demo -> result(actor, demo)).toList());
    }

    @Override
    public DemoResult update(UpdateDemoCommand command) {
        Actor actor = CurrentActor.require("demo.update");
        DemoChange change = command.change();
        Demo.Content content = fromInput(change);
        Demo current = findVisible(actor, command.demoId());
        require(actor, "demo.update", current.ownerId(), current.departmentId());
        checkAmounts(actor, change, current.ownerId(), current.departmentId());
        var saved = repository.update(current.edit(content), change.costSupplied(), change.profitSupplied())
                .orElseThrow(DemoApplicationServiceImpl::notFound);
        AuditTrail.change(saved.id(), "编辑示例，提交字段 " + fields(change));
        return result(actor, saved);
    }

    @Override
    public DeleteDemoResult delete(DeleteDemoCommand command) {
        Actor actor = CurrentActor.require("demo.delete");
        Demo current = findVisible(actor, command.demoId());
        require(actor, "demo.delete", current.ownerId(), current.departmentId());
        if (!repository.delete(current)) throw notFound();
        AuditTrail.change(current.id(), "删除示例");
        return new DeleteDemoResult(command.demoId());
    }

    private static String fields(DemoChange change) {
        return "name,description" + (change.costSupplied() ? ",cost" : "") + (change.profitSupplied() ? ",profit" : "");
    }

    private static DemoScope readScope(Actor actor) {
        if (!actor.has("demo.read")) throw new ForbiddenException();
        return new DemoScope(actor.all("demo.read"), actor.self("demo.read") ? actor.id() : null,
                actor.departments("demo.read"));
    }

    private Demo findVisible(Actor actor, UUID id) {
        return repository.findById(id, readScope(actor)).orElseThrow(DemoApplicationServiceImpl::notFound);
    }

    private static void require(Actor actor, String permission, UUID ownerId, UUID departmentId) {
        if (!actor.allows(permission, ownerId, departmentId)) throw new ForbiddenException();
    }

    private static void checkAmounts(Actor actor, DemoChange change, UUID ownerId, UUID departmentId) {
        if (change.costSupplied()) require(actor, "demo.cost", ownerId, departmentId);
        if (change.profitSupplied()) require(actor, "demo.profit", ownerId, departmentId);
    }

    // 仅将输入校验失败映射为用户错误，仓储读取异常不走此路径。
    private static Demo.Content fromInput(DemoChange change) {
        try {
            return new Demo.Content(change.name(), change.description(), change.cost(), change.profit());
        } catch (DomainException error) {
            throw new InvalidInputException(error.getMessage(), error);
        }
    }

    private static DemoResult result(Actor actor, Demo demo) {
        UUID owner = demo.ownerId();
        UUID department = demo.departmentId();
        var content = demo.content();
        boolean costVisible = actor.allows("demo.cost", owner, department);
        boolean profitVisible = actor.allows("demo.profit", owner, department);
        return new DemoResult(demo.id(), owner, department, content.name(), content.description(),
                costVisible ? content.cost() : null, profitVisible ? content.profit() : null, demo.updatedAt(),
                actor.allows("demo.update", owner, department), actor.allows("demo.delete", owner, department),
                costVisible, profitVisible);
    }

    private static NotFoundException notFound() {
        return new NotFoundException("记录不存在或已删除");
    }
}
