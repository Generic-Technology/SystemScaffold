package com.company.crm.domain.model.customer;

import com.company.crm.domain.model.DomainAggregateRoot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** 客户聚合根，维护客户主数据及其联系人。 */
public final class Customer implements DomainAggregateRoot<UUID> {
    public enum Status { ACTIVE, INACTIVE }

    private final UUID id;
    private final String code;
    private String name;
    private Status status = Status.ACTIVE;
    private final List<Contact> contacts = new ArrayList<>();

    private Customer(UUID id, String code, String name) {
        this.id = Objects.requireNonNull(id, "id");
        this.code = requireText(code, "code");
        this.name = requireText(name, "name");
    }

    public static Customer create(UUID id, String code, String name) {
        return new Customer(id, code, name);
    }

    @Override
    public UUID id() {
        return id;
    }

    public String code() {
        return code;
    }

    public String name() {
        return name;
    }

    public Status status() {
        return status;
    }

    public void rename(String name) {
        this.name = requireText(name, "name");
    }

    public void activate() {
        status = Status.ACTIVE;
    }

    public void deactivate() {
        status = Status.INACTIVE;
    }

    public Contact addContact(UUID contactId, String contactName, String email, String phone) {
        if (status == Status.INACTIVE) {
            throw new IllegalStateException("inactive customer cannot add contact");
        }
        if (contacts.stream().anyMatch(contact -> contact.id().equals(contactId))) {
            throw new IllegalArgumentException("contact already exists: " + contactId);
        }
        Contact contact = Contact.create(contactId, id, contactName, email, phone);
        contacts.add(contact);
        return contact;
    }

    public List<Contact> contacts() {
        return List.copyOf(contacts);
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }
}
