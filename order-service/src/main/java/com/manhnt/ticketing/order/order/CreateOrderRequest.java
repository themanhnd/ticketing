package com.manhnt.ticketing.order.order;

import java.util.List;

import org.hibernate.validator.constraints.UniqueElements;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(
        @NotNull Long eventId,
        @NotEmpty @Size(max = 8) @UniqueElements List<Long> seatIds,
        @NotBlank @Email String customerEmail) {
}