package com.manhnt.ticketing.inventory.seat;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.manhnt.ticketing.inventory.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "ticketing.stock.reconcile-interval=1h")   // không cho job tự chạy xen vào test
class StandingStockReconcilerTest {

    @Autowired StandingStockReconciler reconciler;
    @Autowired StandingStockGate gate;
    @Autowired JdbcTemplate jdbc;

    @Test
    void fixesRedisOnlyAfterSeeingTheSameDriftTwice() {
        insertStock(904, 6);
        gate.load(904L, 9);                                // Redis thừa 3

        reconciler.reconcile();
        assertThat(gate.current(904L)).as("lần 1: chỉ ghi nhận").isEqualTo(9);

        reconciler.reconcile();
        assertThat(gate.current(904L)).as("lần 2: sửa").isEqualTo(6);
    }

    @Test
    void reloadsMissingStock() {
        insertStock(905, 4);

        reconciler.reconcile();

        assertThat(gate.current(905L)).isEqualTo(4);
    }

    private void insertStock(long sectionId, int remaining) {
        jdbc.update("INSERT INTO section_stocks (section_id, event_id, total, remaining) VALUES (?, 1, 10, ?)",
                sectionId, remaining);
    }
}
