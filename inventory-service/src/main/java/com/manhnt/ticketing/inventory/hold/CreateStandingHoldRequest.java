package com.manhnt.ticketing.inventory.hold;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateStandingHoldRequest(
        @NotNull Long eventId,
        @NotNull Long sectionId,
        @Min(1) @Max(8) int quantity) {
}