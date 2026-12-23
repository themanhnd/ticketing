package com.manhnt.ticketing.inventory.seat;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface SectionStockRepository extends JpaRepository<SectionStock, Long> {
    boolean existsByEventId(Long eventId);

    // Trừ vé NGUYÊN TỬ: DB tự tính từ giá trị hiện tại, và chỉ trừ khi còn đủ
    @Modifying
    @Query(value = """
            UPDATE section_stocks SET remaining = remaining - :quantity
            WHERE section_id = :sectionId AND event_id = :eventId AND remaining >= :quantity
            """, nativeQuery = true)
    int takeIfEnough(@Param("eventId") Long eventId,
                     @Param("sectionId") Long sectionId,
                     @Param("quantity") int quantity);

    // Cộng trả vé đứng của một lượt giữ. Gộp theo khu (SUM) phòng khi một lượt giữ có nhiều dòng cùng khu.
    @Modifying
    @Query(value = """
            UPDATE section_stocks s SET remaining = s.remaining + i.qty
            FROM (SELECT section_id, SUM(quantity) AS qty
                  FROM hold_standing_items WHERE hold_id = :holdId
                  GROUP BY section_id) i
            WHERE s.section_id = i.section_id
            """, nativeQuery = true)
    int releaseByHold(@Param("holdId") UUID holdId);
}