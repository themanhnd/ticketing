package com.manhnt.ticketing.inventory.hold;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.manhnt.ticketing.inventory.common.BusinessRuleException;
import com.manhnt.ticketing.inventory.seat.Seat;
import com.manhnt.ticketing.inventory.seat.SeatRepository;

@Service
public class IdempotentHoldService {

    private final HoldService holdService;
    private final HoldRepository holdRepository;
    private final SeatRepository seatRepository;

    public IdempotentHoldService(HoldService holdService, HoldRepository holdRepository,
                                 SeatRepository seatRepository) {
        this.holdService = holdService;
        this.holdRepository = holdRepository;
        this.seatRepository = seatRepository;
    }

    public HoldResponse create(CreateHoldRequest request, String key) {
        if (key == null) {
            return holdService.create(request);
        }
        Optional<HoldResponse> previous = findPrevious(request, key);
        if (previous.isPresent()) {
            return previous.get();
        }
        try {
            return holdService.create(request, key);
        } catch (DataIntegrityViolationException e) {
            // Hai request cùng mã chạy song song: request kia thắng, trả kết quả của nó
            return findPrevious(request, key).orElseThrow(() -> e);
        }
    }

    private Optional<HoldResponse> findPrevious(CreateHoldRequest request, String key) {
        return holdRepository.findByIdempotencyKey(key).map(hold -> {
            if (hold.getStatus() != HoldStatus.ACTIVE) {
                throw new BusinessRuleException("Lượt giữ này đã kết thúc, vui lòng chọn lại ghế");
            }
            List<Seat> seats = seatRepository.findByHoldId(hold.getId());
            Set<Long> heldIds = seats.stream().map(Seat::getId).collect(Collectors.toSet());
            if (!hold.getEventId().equals(request.eventId()) || !heldIds.equals(new HashSet<>(request.seatIds()))) {
                throw new BusinessRuleException("Idempotency-Key này đã dùng cho một yêu cầu khác");
            }
            return HoldResponse.from(hold, seats);
        });
    }
}