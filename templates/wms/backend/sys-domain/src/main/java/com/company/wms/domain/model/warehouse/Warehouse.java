package com.company.wms.domain.model.warehouse;

import com.company.wms.domain.model.DomainAggregateRoot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** 仓库聚合根，维护仓库及其库位。 */
public final class Warehouse implements DomainAggregateRoot<UUID> {
    private final UUID id;
    private final String code;
    private String name;
    private final List<Location> locations = new ArrayList<>();

    private Warehouse(UUID id, String code, String name) {
        this.id = Objects.requireNonNull(id, "id");
        this.code = requireText(code, "code");
        this.name = requireText(name, "name");
    }

    public static Warehouse create(UUID id, String code, String name) {
        return new Warehouse(id, code, name);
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

    public void rename(String name) {
        this.name = requireText(name, "name");
    }

    public Location addLocation(UUID locationId, String locationCode) {
        Location location = Location.create(locationId, id, locationCode);
        locations.add(location);
        return location;
    }

    public List<Location> locations() {
        return List.copyOf(locations);
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }
}
