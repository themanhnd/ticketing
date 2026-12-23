package com.manhnt.ticketing.inventory.hold;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.manhnt.ticketing.inventory.TestcontainersConfiguration;
import com.manhnt.ticketing.inventory.common.BusinessRuleException;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class StandingHoldConcurrencyTest {

    static final long SECTION = 900L;
    static final int TICKETS = 10;
    static final int PEOPLE = 50;

    @Autowired HoldService holdService;
    @Autowired JdbcTemplate jdbc;

    @Test
    void neverSellsMoreStandingTicketsThanAvailable() throws Exception {
        jdbc.update("INSERT INTO section_stocks (section_id, event_id, total, remaining) VALUES (?, 1, ?, ?)",
                SECTION, TICKETS, TICKETS);

        ExecutorService pool = Executors.newFixedThreadPool(PEOPLE);
        CountDownLatch startSignal = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        List<Future<Void>> results = new ArrayList<>();

        for (int i = 0; i < PEOPLE; i++) {
            results.add(pool.submit(() -> {
                startSignal.await();
                try {
                    holdService.createStanding(new CreateStandingHoldRequest(1L, SECTION, 1));
                    succeeded.incrementAndGet();
                } catch (BusinessRuleException e) {
                    rejected.incrementAndGet();
                }
                return null;
            }));
        }
        startSignal.countDown();
        for (Future<Void> r : results) {
            r.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        Integer remaining = jdbc.queryForObject(
                "SELECT remaining FROM section_stocks WHERE section_id = ?", Integer.class, SECTION);
        Integer held = jdbc.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM hold_standing_items WHERE section_id = ?", Integer.class, SECTION);
        System.out.println(">>> thắng=" + succeeded + ", thua=" + rejected
                + ", còn lại=" + remaining + ", đã giữ=" + held);

        assertThat(succeeded.get()).as("số người giữ được vé").isEqualTo(TICKETS);
        assertThat(remaining).as("số vé còn lại").isZero();
        assertThat(held + remaining).as("đã giữ + còn lại phải bằng tổng").isEqualTo(TICKETS);
    }
}