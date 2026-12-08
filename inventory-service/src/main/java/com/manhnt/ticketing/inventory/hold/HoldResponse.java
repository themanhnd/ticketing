package com.manhnt.ticketing.inventory.hold;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.manhnt.ticketing.inventory.seat.Seat;

public record HoldResponse(UUID holdId, Long eventId, Instant expiresAt, List<HeldSeat> seats) {

    public record HeldSeat(Long seatId, Long sectionId) {
    }

    static HoldResponse from(Hold hold, List<Seat> seats) {
        return new HoldResponse(hold.getId(), hold.getEventId(), hold.getExpiresAt(),
                seats.stream().map(s -> new HeldSeat(s.getId(), s.getSectionId())).toList());
    }
}