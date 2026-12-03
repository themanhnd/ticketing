package com.manhnt.ticketing.inventory.seat;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.manhnt.ticketing.inventory.common.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
public class SeatQueryService {

    private final SeatRepository seatRepository;

    public SeatQueryService(SeatRepository seatRepository) {
        this.seatRepository = seatRepository;
    }

    public SectionSeatsResponse getSectionSeats(Long eventId, Long sectionId) {
        List<Seat> seats = seatRepository
                .findByEventIdAndSectionIdOrderBySeatRowAscSeatNumberAsc(eventId, sectionId);

        if (seats.isEmpty()) {
            throw new ResourceNotFoundException(
                    "Không có ghế số cho khu " + sectionId + " của sự kiện " + eventId);
        }

        long available = seats.stream()
                .filter(s -> s.getStatus() == SeatStatus.AVAILABLE)
                .count();

        return new SectionSeatsResponse(eventId, sectionId, available,
                seats.stream().map(SeatResponse::from).toList());
    }
}