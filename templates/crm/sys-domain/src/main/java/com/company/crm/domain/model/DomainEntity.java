package com.company.crm.domain.model;

/** 具有独立身份的领域实体。 */
public interface DomainEntity<ID> {
    ID id();
}
