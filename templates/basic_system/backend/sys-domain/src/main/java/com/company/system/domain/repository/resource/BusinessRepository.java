package com.company.system.domain.repository.resource;

import com.company.system.domain.model.resource.BusinessRecord;
import com.company.system.domain.repository.DomainRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface BusinessRepository<T extends BusinessRecord> extends DomainRepository {
    record Scope(boolean all, UUID ownerId, Set<UUID> departments) {}

    List<T> list(Scope scope);
    Optional<T> find(UUID id, Scope scope);
    void insert(T row);
    Optional<T> update(T row, Set<String> supplied);
    boolean delete(T row);

    /** 只为声明过的关联查找可读目标，批量处理列表中的引用。 */
    default Set<UUID> readable(String target, Set<UUID> ids, Scope scope) {
        return Set.of();
    }
}
