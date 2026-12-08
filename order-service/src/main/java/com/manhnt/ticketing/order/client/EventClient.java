package com.manhnt.ticketing.order.client;

import com.manhnt.ticketing.order.client.EventApi;
import com.manhnt.ticketing.order.common.ResourceNotFoundException;
import com.manhnt.ticketing.order.common.ServiceUnavailableException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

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