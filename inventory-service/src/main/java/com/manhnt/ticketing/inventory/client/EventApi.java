package com.manhnt.ticketing.inventory.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange("/api/events")
public interface EventApi {

    @GetExchange("/{id}")
    EventInfo getEvent(@PathVariable Long id);
}