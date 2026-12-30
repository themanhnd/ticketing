package com.manhnt.ticketing.inventory.seat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;

import com.manhnt.ticketing.inventory.seat.StandingStockGate.Result;

class StandingStockGateFailureTest {

    // Một Redis "chết": gọi gì cũng ném lỗi kết nối
    StringRedisTemplate deadRedis = mock(StringRedisTemplate.class, call -> {
        throw new RedisConnectionFailureException("Redis đã tắt");
    });
    StandingStockGate gate = new StandingStockGate(deadRedis);

    @Test
    void deadRedisNeverBreaksTheCaller() {
        assertThat(gate.tryTake(1L, 1)).isEqualTo(Result.UNAVAILABLE);
        assertThatNoException().isThrownBy(() -> gate.giveBack(1L, 1));
        assertThatNoException().isThrownBy(() -> gate.load(1L, 10));
    }
}