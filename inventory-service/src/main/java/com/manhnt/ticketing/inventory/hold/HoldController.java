package com.manhnt.ticketing.inventory.hold;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/holds")
public class HoldController {

    private final IdempotentHoldService idempotentHoldService;
    private final HoldService holdService;

    public HoldController(IdempotentHoldService idempotentHoldService, HoldService holdService) {
        this.idempotentHoldService = idempotentHoldService;
        this.holdService = holdService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HoldResponse create(@Valid @RequestBody CreateHoldRequest request,
                               @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
        return idempotentHoldService.create(request, idempotencyKey);
    }

    @PostMapping("/standing")
    @ResponseStatus(HttpStatus.CREATED)
    public StandingHoldResponse createStanding(@Valid @RequestBody CreateStandingHoldRequest request ,
                                                  @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        return holdService.createStanding(request, idempotencyKey);
    }
}