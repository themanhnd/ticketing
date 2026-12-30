package com.manhnt.ticketing.inventory.seat;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    boolean existsByEventId(Long eventId);

    List<Seat> findByEventIdAndSectionIdOrderBySeatRowAscSeatNumberAsc(Long eventId, Long sectionId);

    // Giữ ghế NGUYÊN TỬ: kiểm tra trạng thái và ghi trong CÙNG một câu lệnh.
    // Trả về số ghế thật sự giữ được.
    @Modifying
    @Query(value = """
            UPDATE seats SET status = 'HELD', hold_id = :holdId
            WHERE id IN (:seatIds) AND event_id = :eventId AND status = 'AVAILABLE'
            """, nativeQuery = true)
    int holdIfAvailable(@Param("eventId") Long eventId,
                        @Param("seatIds") List<Long> seatIds,
                        @Param("holdId") UUID holdId);

    @Modifying
    @Query(value = "UPDATE seats SET status = 'AVAILABLE', hold_id = NULL WHERE hold_id = :holdId AND status = 'HELD'",
            nativeQuery = true)
    int releaseByHold(@Param("holdId") UUID holdId);

    List<Seat> findByHoldId(UUID holdId);
}