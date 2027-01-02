package com.company.system.domain.repository.demo;

import com.company.system.domain.model.demo.Demo;
import com.company.system.domain.repository.DomainRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DemoRepository extends DomainRepository {
    Optional<Demo> findById(UUID id, DemoScope scope);

    List<Demo> findAll(DemoScope scope);

    void insert(Demo demo);

    /** 仅更新明确提交的金额字段，返回数据库实际保存的记录。 */
    Optional<Demo> update(Demo demo, boolean writeCost, boolean writeProfit);

    boolean delete(Demo demo);
}
