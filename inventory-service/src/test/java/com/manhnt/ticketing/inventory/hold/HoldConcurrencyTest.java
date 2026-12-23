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
class HoldConcurrencyTest {

    static final int PEOPLE = 20;

    @Autowired HoldService holdService;
    @Autowired JdbcTemplate jdbc;

    @Test
    void onlyOneOfManyConcurrentRequestsCanHoldTheSameSeat() throws Exception {
        // Arrange: một ghế trống, chèn thẳng bằng SQL
        Long seatId = jdbc.queryForObject(
                "INSERT INTO seats (event_id, section_id, seat_row, seat_number) VALUES (1, 1, 1, 1) RETURNING id",
                Long.class);
        Integer holdsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM holds", Integer.class);

        ExecutorService pool = Executors.newFixedThreadPool(PEOPLE);
        CountDownLatch startSignal = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        List<Future<Void>> results = new ArrayList<>();

        // Act: 20 luồng chờ một hiệu lệnh, rồi cùng lao vào giữ một ghế
        for (int i = 0; i < PEOPLE; i++) {
            results.add(pool.submit(() -> {
                startSignal.await();
                try {
                    holdService.create(new CreateHoldRequest(1L, List.of(seatId)));
                    succeeded.incrementAndGet();
                } catch (BusinessRuleException e) {
                    rejected.incrementAndGet();
                }
                return null;
            }));
        }
        long t0 = System.nanoTime();
        startSignal.countDown();                       // "Chạy!"
        for (Future<Void> r : results) {
            r.get(30, TimeUnit.SECONDS);               // lỗi lạ trong luồng nào cũng làm test đỏ
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.println(">>> 20 luồng xong trong " + ms + " ms, thắng=" + succeeded
                + ", thua=" + rejected );
        pool.shutdown();

        // Assert
        Integer holdsAfter = jdbc.queryForObject("SELECT COUNT(*) FROM holds", Integer.class);
        assertThat(succeeded.get()).as("số người giữ thành công").isEqualTo(1);
        assertThat(rejected.get()).as("số người bị từ chối").isEqualTo(PEOPLE - 1);
        assertThat(holdsAfter - holdsBefore).as("số lượt giữ mới trong DB").isEqualTo(1);
    }
}