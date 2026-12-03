package com.manhnt.ticketing.inventory.client;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;

@Configuration
@ImportHttpServices(group = "event", types = EventApi.class)
public class HttpClientsConfig {
}