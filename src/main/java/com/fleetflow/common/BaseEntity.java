package com.fleetflow.common;

import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import java.util.UUID;

@MappedSuperclass
public abstract class BaseEntity {
    @Id
    private UUID id = UUID.randomUUID();

    @Version
    private Long version;

    public UUID getId() { return id; }
}
