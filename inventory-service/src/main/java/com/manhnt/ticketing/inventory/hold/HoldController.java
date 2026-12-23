package com.manhnt.ticketing.inventory.hold;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/holds")
public class HoldController {

    private final HoldService holdService;

    public HoldController(HoldService holdService) {
        this.holdService = holdService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HoldResponse create(@Valid @RequestBody CreateHoldRequest request) {
        return holdService.create(request);
    }

    @PostMapping("/standing")
    @ResponseStatus(HttpStatus.CREATED)
    public StandingHoldResponse createStanding(@Valid @RequestBody CreateStandingHoldRequest request) {
        return holdService.createStanding(request);
    }
}