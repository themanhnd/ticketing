package com.manhnt.ticketing.inventory.seat;

public record SeatResponse(Long id, int row, int number, SeatStatus status) {
    static SeatResponse from(Seat s) {
        return new SeatResponse(s.getId(), s.getSeatRow(), s.getSeatNumber(), s.getStatus());
    }
}