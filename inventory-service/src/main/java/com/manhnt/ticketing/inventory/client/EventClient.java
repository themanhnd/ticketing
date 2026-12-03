package com.manhnt.ticketing.inventory.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

import com.manhnt.ticketing.inventory.common.ResourceNotFoundException;
import com.manhnt.ticketing.inventory.common.ServiceUnavailableException;

@Component
public class EventClient {

    private final EventApi eventApi;

    public EventClient(EventApi eventApi) {
        this.eventApi = eventApi;
    }

    public EventInfo getEvent(Long eventId) {
        try {
            return eventApi.getEvent(eventId);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Không tìm thấy sự kiện " + eventId);
        } catch (ResourceAccessException ex) {
            throw new ServiceUnavailableException("Không kết nối được tới event-service", ex);
        }
    }
}