package com.manhnt.ticketing.order.client;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;

@Configuration
@ImportHttpServices(group = "event", types = EventApi.class)
@ImportHttpServices(group = "inventory", types = InventoryApi.class)
public class HttpClientsConfig {
}