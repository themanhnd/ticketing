package com.manhnt.ticketing.order.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(UUID id, Long eventId, UUID holdId, String customerEmail,
                            OrderStatus status, BigDecimal totalAmount, Instant createdAt,
                            List<Item> items) {

    public record Item(Long seatId, Long sectionId, BigDecimal price) {
    }

    static OrderResponse from(Order o) {
        return new OrderResponse(o.getId(), o.getEventId(), o.getHoldId(), o.getCustomerEmail(),
                o.getStatus(), o.getTotalAmount(), o.getCreatedAt(),
                o.getItems().stream()
                        .map(i -> new Item(i.getSeatId(), i.getSectionId(), i.getPrice()))
                        .toList());
    }
}