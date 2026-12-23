package com.manhnt.ticketing.inventory.hold;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.manhnt.ticketing.inventory.seat.SeatRepository;
import com.manhnt.ticketing.inventory.seat.SectionStockRepository;

@Component
public class HoldReleaser {

    private final HoldRepository holdRepository;
    private final SeatRepository seatRepository;
    private final SectionStockRepository stockRepository;

    public HoldReleaser(HoldRepository holdRepository, SeatRepository seatRepository,
                        SectionStockRepository stockRepository) {
        this.holdRepository = holdRepository;
        this.seatRepository = seatRepository;
        this.stockRepository = stockRepository;
    }

    @Transactional
    public boolean release(UUID holdId) {
        // Cửa chặn: chỉ MỘT người được chuyển ACTIVE → EXPIRED. Người đến sau nhận 0 và dừng.
        if (holdRepository.markExpired(holdId) == 0) {
            return false;
        }
        seatRepository.releaseByHold(holdId);
        stockRepository.releaseByHold(holdId);
        return true;
    }
}