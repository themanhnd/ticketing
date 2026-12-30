package com.manhnt.ticketing.inventory.hold;

import java.time.Duration;
import java.util.List;

import com.manhnt.ticketing.inventory.seat.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.manhnt.ticketing.inventory.common.BusinessRuleException;
import com.manhnt.ticketing.inventory.common.ResourceNotFoundException;

@Service
public class HoldService {

    static final Duration HOLD_TTL = Duration.ofMinutes(10);

    private final HoldRepository holdRepository;
    private final SeatRepository seatRepository;
    private final StandingStockGate gate;
    private final StandingHoldWriter standingWriter;

    public HoldService(HoldRepository holdRepository, SeatRepository seatRepository,
                       StandingStockGate gate, StandingHoldWriter standingWriter) {
        this.holdRepository = holdRepository;
        this.seatRepository = seatRepository;
        this.gate = gate;
        this.standingWriter = standingWriter;
    }

    public StandingHoldResponse createStanding(CreateStandingHoldRequest request) {
        return createStanding(request, null);
    }

    @Transactional
    public HoldResponse create(CreateHoldRequest request) {
        return create(request, null);
    }

    @Transactional
    public HoldResponse create(CreateHoldRequest request, String idempotencyKey) {
        // 1. Trùng idempotencyKey thì UNIQUE chặn ngay tại đây
        Hold hold = holdRepository.saveAndFlush(new Hold(request.eventId(), HOLD_TTL, idempotencyKey));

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

    // KHÔNG @Transactional: có lời gọi Redis
    public StandingHoldResponse createStanding(CreateStandingHoldRequest request,String key) {
        StandingStockGate.Result gateResult = gate.tryTake(request.sectionId(), request.quantity());
        if (gateResult == StandingStockGate.Result.SOLD_OUT) {
            throw new BusinessRuleException("Khu " + request.sectionId() + " không còn đủ vé đứng");
        }
        try {
            return standingWriter.write(request,key);
        } catch (RuntimeException e) {
            if (gateResult == StandingStockGate.Result.TAKEN) {
                gate.giveBack(request.sectionId(), request.quantity());   // bù trừ
            }
            throw e;
        }
    }
}