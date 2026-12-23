package com.manhnt.ticketing.inventory.hold;

import java.util.UUID;

import jakarta.persistence.*;

@Entity
@Table(name = "hold_standing_items")
public class HoldStandingItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID holdId;
    private Long sectionId;
    private int quantity;

    protected HoldStandingItem() {
    }

    HoldStandingItem(UUID holdId, Long sectionId, int quantity) {
        this.holdId = holdId;
        this.sectionId = sectionId;
        this.quantity = quantity;
    }

    public Long getId() { return id; }
    public UUID getHoldId() { return holdId; }
    public Long getSectionId() { return sectionId; }
    public int getQuantity() { return quantity; }
}