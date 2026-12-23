package com.manhnt.ticketing.inventory.hold;

import java.time.Instant;
import java.util.UUID;

public record StandingHoldResponse(UUID holdId, Long eventId, Long sectionId, int quantity, Instant expiresAt) {
}