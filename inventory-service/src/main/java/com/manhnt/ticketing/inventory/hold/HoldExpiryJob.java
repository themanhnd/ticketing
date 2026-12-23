package com.manhnt.ticketing.inventory.hold;

import java.util.List;
import java.util.UUID;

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

    public HoldExpiryJob(HoldRepository holdRepository, HoldReleaser releaser) {
        this.holdRepository = holdRepository;
        this.releaser = releaser;
    }

    @Scheduled(initialDelayString = "${ticketing.hold.release-interval:60s}",
            fixedDelayString = "${ticketing.hold.release-interval:60s}")
    public void releaseExpiredHolds() {
        List<UUID> expired = holdRepository.findExpiredIds(BATCH_SIZE);
        int released = 0;
        for (UUID id : expired) {
            if (releaser.release(id)) {
                released++;
            }
        }
        if (released > 0) {
            log.info("Đã nhả {} lượt giữ hết hạn", released);
        }
    }
}