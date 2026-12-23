package com.manhnt.ticketing.inventory.seat;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}