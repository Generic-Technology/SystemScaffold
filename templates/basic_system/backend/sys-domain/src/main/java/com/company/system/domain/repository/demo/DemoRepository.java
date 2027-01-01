package com.company.system.domain.repository.demo;

import com.company.system.domain.model.demo.Demo;
import com.company.system.domain.repository.DomainRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DemoRepository extends DomainRepository {
    Optional<Demo> findById(UUID id);

    List<Demo> findAll();

    void insert(Demo demo);

    boolean update(Demo demo);

    boolean delete(UUID id);
}
