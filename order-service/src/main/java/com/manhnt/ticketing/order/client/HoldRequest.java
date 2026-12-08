package com.manhnt.ticketing.order.client;

import java.util.List;

public record HoldRequest(Long eventId, List<Long> seatIds) {
}