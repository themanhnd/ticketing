package com.manhnt.ticketing.order.client;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record HoldInfo(UUID holdId, Long eventId, Instant expiresAt, List<HeldSeat> seats) {

    public record HeldSeat(Long seatId, Long sectionId) {
    }
}