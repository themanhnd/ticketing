package com.manhnt.ticketing.inventory.hold;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.manhnt.ticketing.inventory.common.BusinessRuleException;
import com.manhnt.ticketing.inventory.common.ResourceNotFoundException;
import com.manhnt.ticketing.inventory.seat.SectionStockRepository;

@Component
public class StandingHoldWriter {

    private final HoldRepository holdRepository;
    private final SectionStockRepository stockRepository;
    private final HoldStandingItemRepository standingItemRepository;

    public StandingHoldWriter(HoldRepository holdRepository, SectionStockRepository stockRepository,
                              HoldStandingItemRepository standingItemRepository) {
        this.holdRepository = holdRepository;
        this.stockRepository = stockRepository;
        this.standingItemRepository = standingItemRepository;
    }

    @Transactional
    public StandingHoldResponse write(CreateStandingHoldRequest request, String idempotencyKey) {
        int updated = stockRepository.takeIfEnough(request.eventId(), request.sectionId(), request.quantity());
        if (updated == 0) {
            throw explainFailure(request);
        }
        Hold hold = holdRepository.saveAndFlush(new Hold(request.eventId(), HoldService.HOLD_TTL, idempotencyKey));
        standingItemRepository.save(new HoldStandingItem(hold.getId(), request.sectionId(), request.quantity()));
        return new StandingHoldResponse(hold.getId(), request.eventId(), request.sectionId(),
                request.quantity(), hold.getExpiresAt());
    }

    private RuntimeException explainFailure(CreateStandingHoldRequest request) {
        return stockRepository.findById(request.sectionId())
                .<RuntimeException>map(stock -> !stock.getEventId().equals(request.eventId())
                        ? new BusinessRuleException("Khu " + request.sectionId() + " không thuộc sự kiện " + request.eventId())
                        : new BusinessRuleException("Khu " + request.sectionId() + " chỉ còn " + stock.getRemaining() + " vé đứng"))
                .orElseGet(() -> new ResourceNotFoundException("Không có khu vé đứng " + request.sectionId()));
    }
}