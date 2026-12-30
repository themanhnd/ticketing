package com.manhnt.ticketing.inventory.seat;

import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

// Cổng chặn sớm đặt TRƯỚC PostgreSQL. Không phải nguồn sự thật.
@Component
public class StandingStockGate {

    public enum Result { TAKEN, SOLD_OUT, NOT_LOADED }

    private static final RedisScript<Long> TAKE =
            RedisScript.of(new ClassPathResource("lua/take_standing.lua"), Long.class);
    private static final RedisScript<Long> GIVE_BACK =
            RedisScript.of(new ClassPathResource("lua/give_back_standing.lua"), Long.class);

    private final StringRedisTemplate redis;

    public StandingStockGate(StringRedisTemplate redis) {
        this.redis = redis;
    }

    // Nạp tồn kho. Đã có key thì giữ nguyên, không ghi đè số đang bán
    public void load(Long sectionId, int remaining) {
        redis.opsForValue().setIfAbsent(key(sectionId), String.valueOf(remaining));
    }

    public Result tryTake(Long sectionId, int quantity) {
        Long result = redis.execute(TAKE, List.of(key(sectionId)), String.valueOf(quantity));
        return switch (result.intValue()) {
            case 1 -> Result.TAKEN;
            case 0 -> Result.SOLD_OUT;
            default -> Result.NOT_LOADED;
        };
    }

    public void giveBack(Long sectionId, int quantity) {
        redis.execute(GIVE_BACK, List.of(key(sectionId)), String.valueOf(quantity));
    }

    private static String key(Long sectionId) {
        return "stock:standing:" + sectionId;
    }
}