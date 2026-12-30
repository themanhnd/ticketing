package com.manhnt.ticketing.inventory.hold;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.*;

@Entity
@Table(name = "holds")
public class Hold {

    @Id
    private UUID id;

    private Long eventId;

    @Enumerated(EnumType.STRING)
    private HoldStatus status;

    private Instant expiresAt;
    private Instant createdAt;

    private String idempotencyKey;

    protected Hold() {
    }

    Hold(Long eventId, Duration ttl) {
        this(eventId, ttl, null);
    }

    Hold(Long eventId, Duration ttl, String idempotencyKey) {
        this.id = UUID.randomUUID();
        this.eventId = eventId;
        this.status = HoldStatus.ACTIVE;
        this.createdAt = Instant.now();
        this.expiresAt = createdAt.plus(ttl);
        this.idempotencyKey = idempotencyKey;
    }

    public UUID getId() { return id; }
    public Long getEventId() { return eventId; }
    public HoldStatus getStatus() { return status; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
}