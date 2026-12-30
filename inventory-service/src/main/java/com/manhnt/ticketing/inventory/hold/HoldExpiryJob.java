package com.manhnt.ticketing.inventory.hold;

import java.util.List;
import java.util.UUID;

import com.manhnt.ticketing.inventory.seat.StandingStockGate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class HoldExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(HoldExpiryJob.class);
    static final int BATCH_SIZE = 100;

    private final HoldRepository holdRepository;
    private final HoldReleaser releaser;
    private final HoldStandingItemRepository standingItemRepository;
    private final StandingStockGate gate;

    public HoldExpiryJob(HoldRepository holdRepository, HoldReleaser releaser,
                         HoldStandingItemRepository standingItemRepository, StandingStockGate gate) {
        this.holdRepository = holdRepository;
        this.releaser = releaser;
        this.standingItemRepository = standingItemRepository;
        this.gate = gate;
    }

    @Scheduled(initialDelayString = "${ticketing.hold.release-interval:60s}",
            fixedDelayString = "${ticketing.hold.release-interval:60s}")
    public void releaseExpiredHolds() {
        List<UUID> expired = holdRepository.findExpiredIds(BATCH_SIZE);
        int released = 0;
        for (UUID id : expired) {
            if (releaser.release(id)) {       // transaction đã COMMIT khi dòng này trả về
                giveBackToGate(id);
                released++;
            }
        }
        if (released > 0) {
            log.info("Đã nhả {} lượt giữ hết hạn", released);
        }
    }

    private void giveBackToGate(UUID holdId) {
        for (HoldStandingItem item : standingItemRepository.findByHoldId(holdId)) {
            try {
                gate.giveBack(item.getSectionId(), item.getQuantity());
            } catch (RuntimeException e) {
                // PostgreSQL đã đúng. Redis thiếu vé, bước đối soát sẽ sửa
                log.warn("Không trả được {} vé khu {} về Redis", item.getQuantity(), item.getSectionId(), e);
            }
        }
    }
}