package com.manhnt.ticketing.inventory.hold;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.manhnt.ticketing.inventory.TestcontainersConfiguration;
import com.manhnt.ticketing.inventory.seat.StandingStockGate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class StandingHoldGateTest {

    @Autowired HoldService holdService;
    @Autowired HoldExpiryJob job;
    @Autowired StandingStockGate gate;
    @Autowired JdbcTemplate jdbc;

    @Test
    void ticketsOfExpiredHoldsCanBeBoughtAgain() {
        jdbc.update("INSERT INTO section_stocks (section_id, event_id, total, remaining) VALUES (903, 1, 2, 2)");
        gate.load(903L, 2);

        // Khách A giữ hết 2 vé rồi bỏ đi, lượt giữ hết hạn và được job nhả
        StandingHoldResponse a = holdService.createStanding(new CreateStandingHoldRequest(1L, 903L, 2));
        jdbc.update("UPDATE holds SET expires_at = now() - interval '1 minute' WHERE id = ?", a.holdId());
        job.releaseExpiredHolds();

        System.out.println(">>> PostgreSQL còn: " + jdbc.queryForObject(
                "SELECT remaining FROM section_stocks WHERE section_id = 903", Integer.class));

        // Khách B phải mua được 2 vé đó
        StandingHoldResponse b = holdService.createStanding(new CreateStandingHoldRequest(1L, 903L, 2));
        assertThat(b.quantity()).isEqualTo(2);
    }
}