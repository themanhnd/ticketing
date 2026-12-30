package com.manhnt.ticketing.inventory.hold;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.*;
import java.util.concurrent.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.manhnt.ticketing.inventory.TestcontainersConfiguration;
import com.manhnt.ticketing.inventory.common.BusinessRuleException;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class IdempotentHoldServiceTest {

    @Autowired IdempotentHoldService service;
    @Autowired JdbcTemplate jdbc;

    @Test
    void tenIdenticalRequestsAtOnceCreateOneHold() throws Exception {
        String key = UUID.randomUUID().toString();
        CreateHoldRequest request = new CreateHoldRequest(1L, List.of(insertSeat(1)));
        Callable<UUID> click = () -> service.create(request, key).holdId();

        Set<UUID> holdIds = new HashSet<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            for (Future<UUID> f : pool.invokeAll(Collections.nCopies(10, click))) {
                holdIds.add(f.get());
            }
        }

        assertThat(holdIds).as("mọi lần bấm nhận cùng một lượt giữ").hasSize(1);
    }

    @Test
    void sameKeyWithDifferentSeatsIsRejected() {
        String key = UUID.randomUUID().toString();
        service.create(new CreateHoldRequest(1L, List.of(insertSeat(2))), key);

        CreateHoldRequest otherSeat = new CreateHoldRequest(1L, List.of(insertSeat(3)));
        assertThatThrownBy(() -> service.create(otherSeat, key))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("yêu cầu khác");
    }

    private Long insertSeat(int number) {
        return jdbc.queryForObject(
                "INSERT INTO seats (event_id, section_id, seat_row, seat_number) VALUES (1, 30, 1, ?) RETURNING id",
                Long.class, number);
    }
}