package com.company.system.application.resource;

import com.company.system.application.exception.ForbiddenException;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.exception.NotFoundException;
import com.company.system.application.resource.ResourceOperations.*;
import com.company.system.application.security.Actor;
import com.company.system.application.security.AuditTrail;
import com.company.system.application.security.CurrentActor;
import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.resource.BusinessField;
import com.company.system.domain.model.resource.BusinessRecord;
import com.company.system.domain.repository.resource.BusinessRepository;
import com.company.system.domain.repository.resource.BusinessRepository.Scope;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** 通用权限与数据流。各业务服务持有独立的字段定义、构造函数和仓储。 */
public abstract class ResourceService<T extends BusinessRecord> {
    private final String resource;
    private final List<BusinessField> fields;
    private final BusinessRepository<T> repository;

    protected ResourceService(String resource, List<BusinessField> fields, BusinessRepository<T> repository) {
        this.resource = resource;
        this.fields = List.copyOf(fields);
        this.repository = repository;
    }

    protected abstract T build(UUID id, UUID ownerId, UUID departmentId, Instant updatedAt, Map<String, Object> values);

    public Rows list(ListQuery query) {
        var actor = CurrentActor.require(resource + ".read");
        return new Rows(present(actor, repository.list(scope(actor, resource))));
    }

    public Row get(GetQuery query) {
        var actor = CurrentActor.require(resource + ".read");
        return present(actor, List.of(visible(actor, query.id()))).getFirst();
    }

    public Row create(CreateCommand command) {
        var actor = CurrentActor.require(resource + ".create");
        require(actor, "read", actor.id(), actor.departmentId());
        require(actor, "create", actor.id(), actor.departmentId());
        var row = prepare(actor, null, command.fields());
        repository.insert(row);
        AuditTrail.change(row.id(), "新增记录，提交字段 " + String.join(",", command.fields().keySet()));
        return present(actor, List.of(row)).getFirst();
    }

    public Row update(UpdateCommand command) {
        var actor = CurrentActor.require(resource + ".update");
        var original = visible(actor, command.id());
        require(actor, "update", original.ownerId(), original.departmentId());
        var row = prepare(actor, original, command.fields());
        var saved = repository.update(row, command.fields().keySet()).orElseThrow(ResourceService::missing);
        AuditTrail.change(row.id(), "编辑记录，提交字段 " + String.join(",", command.fields().keySet()));
        return present(actor, List.of(saved)).getFirst();
    }

    public Removed delete(DeleteCommand command) {
        var actor = CurrentActor.require(resource + ".delete");
        var original = visible(actor, command.id());
        require(actor, "delete", original.ownerId(), original.departmentId());
        if (!repository.delete(original)) throw missing();
        AuditTrail.change(original.id(), "删除记录");
        return new Removed(original.id());
    }

    private T prepare(Actor actor, T original, Map<String, Object> input) {
        if (input == null || (original != null && input.isEmpty())) throw new InvalidInputException("请提交业务字段");
        Set<String> unknown = new HashSet<>(input.keySet());
        for (var field : fields) unknown.remove(field.name());
        if (!unknown.isEmpty()) throw new InvalidInputException("包含未声明的业务字段");

        UUID owner = original == null ? actor.id() : original.ownerId();
        UUID department = original == null ? actor.departmentId() : original.departmentId();
        var values = original == null ? new LinkedHashMap<String, Object>() : new LinkedHashMap<>(original.values());
        try {
            for (var field : fields) {
                boolean supplied = input.containsKey(field.name());
                if (!supplied && (original != null || !field.required())) continue;
                if (field.sensitive()) require(actor, "field." + field.name(), owner, department);
                Object value = field.parse(input.get(field.name()));
                if (field.references() != null) checkReference(actor, field.references(), values.get(field.name()), value);
                values.put(field.name(), value);
            }
            return build(original == null ? UUID.randomUUID() : original.id(), owner, department,
                    Instant.now().truncatedTo(ChronoUnit.MICROS), values);
        } catch (DomainException error) {
            throw new InvalidInputException(error.getMessage(), error);
        }
    }

    private void checkReference(Actor actor, String target, Object previous, Object next) {
        if (!actor.has(target + ".read")) throw new ForbiddenException();
        var ids = new HashSet<UUID>();
        if (previous != null) ids.add((UUID) previous);
        if (next != null) ids.add((UUID) next);
        if (ids.isEmpty()) return;
        Set<UUID> permitted = repository.readable(target, ids, scope(actor, target));
        if (previous != null && !permitted.contains(previous)) throw new ForbiddenException();
        if (next != null && !permitted.contains(next)) throw new InvalidInputException("关联记录不存在或不可访问");
    }

    // 在展示前按目标资源批量检查关联，避免泄露无权访问的编号。
    private List<Row> present(Actor actor, List<T> items) {
        var references = new HashMap<String, Set<UUID>>();
        var views = new ArrayList<Map<String, Object>>(items.size());
        for (var item : items) {
            var values = new LinkedHashMap<>(item.values());
            for (var field : fields) {
                boolean allowed = !field.sensitive()
                        || actor.allows(resource + ".field." + field.name(), item.ownerId(), item.departmentId());
                if (allowed && field.references() != null) {
                    String target = field.references();
                    allowed = actor.has(target + ".read");
                    if (allowed && values.get(field.name()) instanceof UUID id) {
                        references.computeIfAbsent(target, key -> new HashSet<>()).add(id);
                    }
                }
                if (!allowed) values.remove(field.name());
                else if (values.get(field.name()) instanceof BigDecimal number) values.put(field.name(), number.toPlainString());
            }
            views.add(values);
        }
        references.replaceAll((target, ids) -> repository.readable(target, ids, scope(actor, target)));
        var rows = new ArrayList<Row>(items.size());
        for (int i = 0; i < items.size(); i++) {
            var item = items.get(i);
            var values = views.get(i);
            for (var field : fields) {
                if (field.references() != null && values.get(field.name()) instanceof UUID id
                        && !references.get(field.references()).contains(id)) {
                    values.remove(field.name());
                }
            }
            rows.add(new Row(item.id(), item.ownerId(), item.departmentId(), item.updatedAt(),
                    actor.allows(resource + ".update", item.ownerId(), item.departmentId()),
                    actor.allows(resource + ".delete", item.ownerId(), item.departmentId()),
                    Collections.unmodifiableMap(values), List.copyOf(values.keySet())));
        }
        return List.copyOf(rows);
    }

    private T visible(Actor actor, UUID id) {
        if (!actor.has(resource + ".read")) throw new ForbiddenException();
        return repository.find(id, scope(actor, resource)).orElseThrow(ResourceService::missing);
    }

    private void require(Actor actor, String action, UUID owner, UUID department) {
        if (!actor.allows(resource + "." + action, owner, department)) throw new ForbiddenException();
    }

    private static Scope scope(Actor actor, String target) {
        String read = target + ".read";
        return new Scope(actor.all(read), actor.self(read) ? actor.id() : null, actor.departments(read));
    }

    private static NotFoundException missing() {
        return new NotFoundException("记录不存在或已删除");
    }
}
