package com.manhnt.ticketing.inventory.hold;

import java.time.Duration;
import java.util.List;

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

    public HoldService(HoldRepository holdRepository, SeatRepository seatRepository) {
        this.holdRepository = holdRepository;
        this.seatRepository = seatRepository;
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
}