package com.manhnt.ticketing.inventory.hold;

import java.time.Duration;
import java.util.List;

import com.manhnt.ticketing.inventory.seat.SectionStock;
import com.manhnt.ticketing.inventory.seat.SectionStockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.manhnt.ticketing.inventory.common.BusinessRuleException;
import com.manhnt.ticketing.inventory.common.ResourceNotFoundException;
import com.manhnt.ticketing.inventory.seat.Seat;
import com.manhnt.ticketing.inventory.seat.SeatRepository;

@Service
public class HoldService {

    static final Duration HOLD_TTL = Duration.ofMinutes(10);

    private final HoldRepository holdRepository;
    private final SeatRepository seatRepository;
    private final SectionStockRepository stockRepository;               // thêm
    private final HoldStandingItemRepository standingItemRepository;    // thêm

    public HoldService(HoldRepository holdRepository, SeatRepository seatRepository,
                       SectionStockRepository stockRepository,
                       HoldStandingItemRepository standingItemRepository) {
        this.holdRepository = holdRepository;
        this.seatRepository = seatRepository;
        this.stockRepository = stockRepository;
        this.standingItemRepository = standingItemRepository;
    }

    @Transactional
    public HoldResponse create(CreateHoldRequest request) {
        // 1. Tạo lượt giữ, ghi xuống DB NGAY để khoá ngoại seats.hold_id có cái để trỏ vào
        Hold hold = holdRepository.saveAndFlush(new Hold(request.eventId(), HOLD_TTL));

        // 2. Giữ ghế bằng MỘT câu UPDATE có điều kiện
        int held = seatRepository.holdIfAvailable(request.eventId(), request.seatIds(), hold.getId());

        // 3. Thiếu ghế nào là có người lấy trước → báo lỗi, transaction huỷ TOÀN BỘ
        if (held != request.seatIds().size()) {
            throw explainFailure(request, hold);
        }

        List<Seat> seats = seatRepository.findAllById(request.seatIds());
        return HoldResponse.from(hold, seats);
    }

    // Chỉ chạy khi đã thất bại: tìm lý do cụ thể để báo cho khách
    private RuntimeException explainFailure(CreateHoldRequest request, Hold hold) {
        List<Seat> seats = seatRepository.findAllById(request.seatIds());
        if (seats.size() != request.seatIds().size()) {
            return new ResourceNotFoundException("Có ghế không tồn tại");
        }
        for (Seat seat : seats) {
            if (!seat.getEventId().equals(request.eventId())) {
                return new BusinessRuleException("Ghế " + seat.getId() + " không thuộc sự kiện " + request.eventId());
            }
            if (!hold.getId().equals(seat.getHoldId())) {
                return new BusinessRuleException("Ghế " + seat.getId() + " không còn trống");
            }
        }
        return new BusinessRuleException("Không giữ được ghế");
    }

    @Transactional
    public StandingHoldResponse createStanding(CreateStandingHoldRequest request) {
        // 1. Trừ vé bằng MỘT câu UPDATE có điều kiện
        int updated = stockRepository.takeIfEnough(request.eventId(), request.sectionId(), request.quantity());
        if (updated == 0) {
            throw explainStandingFailure(request);
        }

        // 2. Ghi lại lượt giữ (cùng transaction: lỗi ở đây thì lượt trừ vé ở bước 1 cũng bị huỷ)
        Hold hold = holdRepository.saveAndFlush(new Hold(request.eventId(), HOLD_TTL));
        standingItemRepository.save(new HoldStandingItem(hold.getId(), request.sectionId(), request.quantity()));
        return new StandingHoldResponse(hold.getId(), request.eventId(), request.sectionId(),
                request.quantity(), hold.getExpiresAt());
    }

    // Chỉ chạy khi đã thất bại: tìm lý do cụ thể để báo cho khách
    private RuntimeException explainStandingFailure(CreateStandingHoldRequest request) {
        return stockRepository.findById(request.sectionId())
                .<RuntimeException>map(stock -> !stock.getEventId().equals(request.eventId())
                        ? new BusinessRuleException("Khu " + request.sectionId() + " không thuộc sự kiện " + request.eventId())
                        : new BusinessRuleException("Khu " + request.sectionId() + " chỉ còn " + stock.getRemaining() + " vé đứng"))
                .orElseGet(() -> new ResourceNotFoundException("Không có khu vé đứng " + request.sectionId()));
    }
}