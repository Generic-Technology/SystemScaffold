package com.company.crm.domain.model.customer;

import com.company.crm.domain.model.DomainEntity;

import java.util.Objects;
import java.util.UUID;

/** 客户聚合内部的联系人实体。 */
public final class Contact implements DomainEntity<UUID> {
    private final UUID id;
    private final UUID customerId;
    private String name;
    private String email;
    private String phone;

    private Contact(UUID id, UUID customerId, String name, String email, String phone) {
        this.id = Objects.requireNonNull(id, "id");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.name = requireText(name, "name");
        this.email = normalize(email);
        this.phone = normalize(phone);
        if (this.email == null && this.phone == null) {
            throw new IllegalArgumentException("email or phone is required");
        }
    }

    static Contact create(UUID id, UUID customerId, String name, String email, String phone) {
        return new Contact(id, customerId, name, email, phone);
    }

    @Override
    public UUID id() {
        return id;
    }

    public UUID customerId() {
        return customerId;
    }

    public String name() {
        return name;
    }

    public String email() {
        return email;
    }

    public String phone() {
        return phone;
    }

    public void update(String name, String email, String phone) {
        String normalizedEmail = normalize(email);
        String normalizedPhone = normalize(phone);
        if (normalizedEmail == null && normalizedPhone == null) {
            throw new IllegalArgumentException("email or phone is required");
        }
        this.name = requireText(name, "name");
        this.email = normalizedEmail;
        this.phone = normalizedPhone;
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
