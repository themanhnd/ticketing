package com.manhnt.ticketing.inventory.hold;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HoldRepository extends JpaRepository<Hold, UUID> {

    // Lấy tối đa :limit lượt giữ đã hết hạn, cũ nhất trước
    @Query(value = """
            SELECT id FROM holds
            WHERE status = 'ACTIVE' AND expires_at < now()
            ORDER BY expires_at
            LIMIT :limit
            """, nativeQuery = true)
    List<UUID> findExpiredIds(@Param("limit") int limit);

    // Chỉ chuyển sang EXPIRED nếu VẪN đang ACTIVE. Trả 0 nghĩa là ai đó đã xử lý trước.
    @Modifying
    @Query(value = "UPDATE holds SET status = 'EXPIRED' WHERE id = :id AND status = 'ACTIVE'",
            nativeQuery = true)
    int markExpired(@Param("id") UUID id);

    // HoldRepository
    Optional<Hold> findByIdempotencyKey(String idempotencyKey);
}