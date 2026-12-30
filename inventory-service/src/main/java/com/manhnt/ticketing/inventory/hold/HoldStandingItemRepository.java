package com.manhnt.ticketing.inventory.hold;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface HoldStandingItemRepository extends JpaRepository<HoldStandingItem, Long> {
    List<HoldStandingItem> findByHoldId(UUID holdId);
}