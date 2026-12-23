package com.manhnt.ticketing.inventory.hold;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.manhnt.ticketing.inventory.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class HoldExpiryTest {

    @Autowired HoldService holdService;
    @Autowired HoldExpiryJob job;
    @Autowired JdbcTemplate jdbc;

    @Test
    void releasesSeatsAndStandingTicketsOfExpiredHoldsExactlyOnce() {
        // Arrange: một ghế số và một khu 5 vé đứng, rồi giữ cả hai
        Long seatId = jdbc.queryForObject(
                "INSERT INTO seats (event_id, section_id, seat_row, seat_number) VALUES (1, 2, 1, 1) RETURNING id",
                Long.class);
        jdbc.update("INSERT INTO section_stocks (section_id, event_id, total, remaining) VALUES (901, 1, 5, 5)");

        HoldResponse seatHold = holdService.create(new CreateHoldRequest(1L, List.of(seatId)));
        StandingHoldResponse standingHold = holdService.createStanding(new CreateStandingHoldRequest(1L, 901L, 2));

        // Giả lập 10 phút đã trôi qua, thay vì ngồi chờ thật
        jdbc.update("UPDATE holds SET expires_at = now() - interval '1 minute' WHERE id IN (?, ?)",
                seatHold.holdId(), standingHold.holdId());

        // Act: gọi job trực tiếp, HAI lần
        job.releaseExpiredHolds();
        job.releaseExpiredHolds();

        // Assert
        assertThat(jdbc.queryForObject("SELECT status FROM seats WHERE id = ?", String.class, seatId))
                .as("ghế được trả về").isEqualTo("AVAILABLE");
        assertThat(jdbc.queryForObject("SELECT remaining FROM section_stocks WHERE section_id = 901", Integer.class))
                .as("vé đứng được cộng trả ĐÚNG MỘT LẦN").isEqualTo(5);
        assertThat(jdbc.queryForList("SELECT status FROM holds WHERE id IN (?, ?)", String.class,
                seatHold.holdId(), standingHold.holdId()))
                .as("lượt giữ chuyển EXPIRED").containsOnly("EXPIRED");
    }
}