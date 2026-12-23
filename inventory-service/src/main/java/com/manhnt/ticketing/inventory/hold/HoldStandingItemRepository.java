package com.manhnt.ticketing.inventory.hold;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HoldStandingItemRepository extends JpaRepository<HoldStandingItem, Long> {
}