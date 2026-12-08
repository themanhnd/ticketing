package com.manhnt.ticketing.order.client;

import java.util.List;

import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import com.manhnt.ticketing.order.common.BusinessRuleException;
import com.manhnt.ticketing.order.common.ResourceNotFoundException;
import com.manhnt.ticketing.order.common.ServiceUnavailableException;

@Component
public class InventoryClient {

    private final InventoryApi inventoryApi;

    public InventoryClient(InventoryApi inventoryApi) {
        this.inventoryApi = inventoryApi;
    }

    public HoldInfo createHold(Long eventId, List<Long> seatIds) {
        try {
            return inventoryApi.createHold(new HoldRequest(eventId, seatIds));
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException(detailOf(ex, "Có ghế không tồn tại"));
        } catch (HttpClientErrorException.Conflict ex) {
            throw new BusinessRuleException(detailOf(ex, "Không giữ được ghế"));
        } catch (ResourceAccessException | HttpServerErrorException ex) {
            throw new ServiceUnavailableException("Không kết nối được tới inventory-service", ex);
        }
    }

    // Lấy câu "detail" trong ProblemDetail mà inventory trả về, ví dụ "Ghế 5030 không còn trống"
    private static String detailOf(HttpClientErrorException ex, String fallback) {
        try {
            ProblemDetail problem = ex.getResponseBodyAs(ProblemDetail.class);
            return (problem != null && problem.getDetail() != null) ? problem.getDetail() : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }
}