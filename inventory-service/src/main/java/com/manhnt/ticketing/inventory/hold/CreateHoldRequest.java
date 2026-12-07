package com.manhnt.ticketing.inventory.hold;

import java.util.List;

import org.hibernate.validator.constraints.UniqueElements;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateHoldRequest(
        @NotNull Long eventId,
        @NotEmpty @Size(max = 8) @UniqueElements List<Long> seatIds) {
}