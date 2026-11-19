package com.fleetflow.common;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "tenant_sequences")
public class TenantSequence {
    @Id
    private String id;

    @Column(nullable = false)
    private long nextValue = 1;

    protected TenantSequence() {}
    public TenantSequence(String id) { this.id = id; }

    public long getNextValue() { return nextValue; }
    public void setNextValue(long nextValue) { this.nextValue = nextValue; }
}
