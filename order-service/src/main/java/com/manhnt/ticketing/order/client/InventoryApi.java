package com.manhnt.ticketing.order.client;

import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange("/api/holds")
public interface InventoryApi {

    @PostExchange
    HoldInfo createHold(@RequestBody HoldRequest request);
}