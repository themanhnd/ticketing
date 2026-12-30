package com.manhnt.ticketing.inventory.hold;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.*;
import java.util.concurrent.*;

import com.manhnt.ticketing.inventory.seat.StandingStockGate;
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
    @Autowired
    StandingStockGate gate;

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
    @Test
    void tenIdenticalStandingRequestsTakeTicketsOnce() throws Exception {
        jdbc.update("INSERT INTO section_stocks (section_id, event_id, total, remaining) VALUES (920, 1, 100, 100)");
        gate.load(920L, 100);
        String key = UUID.randomUUID().toString();
        CreateStandingHoldRequest request = new CreateStandingHoldRequest(1L, 920L, 2);
        Callable<UUID> click = () -> service.createStanding(request, key).holdId();

        Set<UUID> holdIds = new HashSet<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            for (Future<UUID> f : pool.invokeAll(Collections.nCopies(10, click))) {
                holdIds.add(f.get());
            }
        }

        assertThat(holdIds).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT remaining FROM section_stocks WHERE section_id = 920", Integer.class))
                .as("PostgreSQL chỉ trừ một lần").isEqualTo(98);
        assertThat(gate.current(920L)).as("Redis chỉ trừ một lần").isEqualTo(98);
    }

}