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
        // 1. Đọc các ghế khách chọn
        List<Seat> seats = seatRepository.findAllById(request.seatIds());
        if (seats.size() != request.seatIds().size()) {
            throw new ResourceNotFoundException("Có ghế không tồn tại");
        }
        for (Seat seat : seats) {
            if (!seat.getEventId().equals(request.eventId())) {
                throw new BusinessRuleException("Ghế " + seat.getId() + " không thuộc sự kiện " + request.eventId());
            }
        }

        // 2. Tạo lượt giữ
        Hold hold = holdRepository.save(new Hold(request.eventId(), HOLD_TTL));

        // 3. Giữ từng ghế. Ghế nào không AVAILABLE thì seat.hold() ném lỗi
        seats.forEach(seat -> seat.hold(hold.getId()));

        return HoldResponse.from(hold, seats);
    }
}