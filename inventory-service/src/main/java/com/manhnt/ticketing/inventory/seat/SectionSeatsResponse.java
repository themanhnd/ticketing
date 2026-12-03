package com.manhnt.ticketing.inventory.seat;

import java.util.List;

public record SectionSeatsResponse(Long eventId, Long sectionId, long available, List<SeatResponse> seats) {
}