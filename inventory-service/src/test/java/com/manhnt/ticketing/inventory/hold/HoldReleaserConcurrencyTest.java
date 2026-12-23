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

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class HoldReleaserConcurrencyTest {

    static final int JOBS = 5;

    @Autowired HoldService holdService;
    @Autowired HoldReleaser releaser;
    @Autowired JdbcTemplate jdbc;

    @Test
    void releasingTheSameHoldConcurrentlyReturnsTicketsOnlyOnce() throws Exception {
        // Khu 5 vé. A giữ 2 (sẽ hết hạn), B giữ 2 (vẫn còn hạn) → còn lại 1
        jdbc.update("INSERT INTO section_stocks (section_id, event_id, total, remaining) VALUES (902, 1, 5, 5)");
        StandingHoldResponse a = holdService.createStanding(new CreateStandingHoldRequest(1L, 902L, 2));
        holdService.createStanding(new CreateStandingHoldRequest(1L, 902L, 2));
        jdbc.update("UPDATE holds SET expires_at = now() - interval '1 minute' WHERE id = ?", a.holdId());

        // 5 "job" cùng lúc nhả lượt giữ A, giả lập 5 bản inventory chạy song song
        ExecutorService pool = Executors.newFixedThreadPool(JOBS);
        CountDownLatch startSignal = new CountDownLatch(1);
        AtomicInteger released = new AtomicInteger();
        AtomicInteger blockedByDb = new AtomicInteger();
        List<Future<Void>> results = new ArrayList<>();
        for (int i = 0; i < JOBS; i++) {
            results.add(pool.submit(() -> {
                startSignal.await();
                try {
                    if (releaser.release(a.holdId())) {
                        released.incrementAndGet();
                    }
                } catch (RuntimeException e) {
                    blockedByDb.incrementAndGet();   // bị ràng buộc DB chặn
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
                "SELECT remaining FROM section_stocks WHERE section_id = 902", Integer.class);
        System.out.println(">>> nhả thành công=" + released + ", bị DB chặn=" + blockedByDb + ", còn lại=" + remaining);

        assertThat(released.get()).as("số lần nhả thành công").isEqualTo(1);
        assertThat(remaining).as("còn lại = 5 - 2 (B vẫn giữ)").isEqualTo(3);
    }
}