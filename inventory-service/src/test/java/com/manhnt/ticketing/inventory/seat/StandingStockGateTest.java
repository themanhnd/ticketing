package com.manhnt.ticketing.inventory.seat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.concurrent.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.manhnt.ticketing.inventory.TestcontainersConfiguration;
import com.manhnt.ticketing.inventory.seat.StandingStockGate.Result;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class StandingStockGateTest {

    @Autowired StandingStockGate gate;

    @Test
    void letsThroughExactlyAsManyPeopleAsTickets() throws Exception {
        gate.load(910L, 10);
        Callable<Result> takeOne = () -> gate.tryTake(910L, 1);

        int taken = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(50)) {
            for (Future<Result> f : pool.invokeAll(Collections.nCopies(50, takeOne))) {
                if (f.get() == Result.TAKEN) {
                    taken++;
                }
            }
        }

        assertThat(taken).isEqualTo(10);
        assertThat(gate.tryTake(910L, 1)).isEqualTo(Result.SOLD_OUT);
    }

    @Test
    void ticketsGivenBackCanBeTakenAgain() {
        gate.load(911L, 1);
        assertThat(gate.tryTake(911L, 1)).isEqualTo(Result.TAKEN);
        gate.giveBack(911L, 1);
        assertThat(gate.tryTake(911L, 1)).isEqualTo(Result.TAKEN);
    }

    @Test
    void givingBackToAnUnloadedSectionDoesNotCreateStock() {
        gate.giveBack(912L, 5);
        assertThat(gate.tryTake(912L, 1)).isEqualTo(Result.NOT_LOADED);
    }
}