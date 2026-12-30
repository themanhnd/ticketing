package com.manhnt.ticketing.inventory.seat;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

// Cổng chặn sớm đặt TRƯỚC PostgreSQL. Không phải nguồn sự thật.
@Component
public class StandingStockGate {

    public enum Result { TAKEN, SOLD_OUT, NOT_LOADED, UNAVAILABLE }

    private static final Logger log = LoggerFactory.getLogger(StandingStockGate.class);

    private static final RedisScript<Long> TAKE =
            RedisScript.of(new ClassPathResource("lua/take_standing.lua"), Long.class);
    private static final RedisScript<Long> GIVE_BACK =
            RedisScript.of(new ClassPathResource("lua/give_back_standing.lua"), Long.class);

    private final StringRedisTemplate redis;

    public StandingStockGate(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void load(Long sectionId, int remaining) {
        try {
            redis.opsForValue().setIfAbsent(key(sectionId), String.valueOf(remaining));
        } catch (DataAccessException e) {
            log.warn("Không nạp được tồn kho khu {} lên Redis: {}", sectionId, e.getMessage());
        }
    }

    public Result tryTake(Long sectionId, int quantity) {
        try {
            Long result = redis.execute(TAKE, List.of(key(sectionId)), String.valueOf(quantity));
            return switch (result.intValue()) {
                case 1 -> Result.TAKEN;
                case 0 -> Result.SOLD_OUT;
                default -> Result.NOT_LOADED;
            };
        } catch (DataAccessException e) {
            log.warn("Redis không trả lời, chuyển thẳng xuống PostgreSQL: {}", e.getMessage());
            return Result.UNAVAILABLE;
        }
    }

    public void giveBack(Long sectionId, int quantity) {
        try {
            redis.execute(GIVE_BACK, List.of(key(sectionId)), String.valueOf(quantity));
        } catch (DataAccessException e) {
            log.warn("Không trả được {} vé khu {} về Redis: {}", quantity, sectionId, e.getMessage());
        }
    }

    private static String key(Long sectionId) {
        return "stock:standing:" + sectionId;
    }

    // null = chưa nạp, hoặc Redis không trả lời
    public Integer current(Long sectionId) {
        try {
            String value = redis.opsForValue().get(key(sectionId));
            return value == null ? null : Integer.valueOf(value);
        } catch (DataAccessException e) {
            return null;
        }
    }

    // Cộng phần chênh lệch (có thể âm), KHÔNG ghi đè
    public void adjust(Long sectionId, int delta) {
        giveBack(sectionId, delta);
    }
}