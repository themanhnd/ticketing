package com.manhnt.ticketing.inventory.seat;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    boolean existsByEventId(Long eventId);

    List<Seat> findByEventIdAndSectionIdOrderBySeatRowAscSeatNumberAsc(Long eventId, Long sectionId);
}