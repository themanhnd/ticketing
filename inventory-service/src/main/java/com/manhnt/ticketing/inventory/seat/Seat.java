package com.manhnt.ticketing.inventory.seat;

import com.manhnt.ticketing.inventory.common.BusinessRuleException;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "seats")
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private UUID holdId;
    private Long eventId;
    private Long sectionId;
    private int seatRow;
    private int seatNumber;

    @Enumerated(EnumType.STRING)
    private SeatStatus status;

    protected Seat() {
    }

    Seat(Long eventId, Long sectionId, int seatRow, int seatNumber) {
        this.eventId = eventId;
        this.sectionId = sectionId;
        this.seatRow = seatRow;
        this.seatNumber = seatNumber;
        this.status = SeatStatus.AVAILABLE;
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public Long getSectionId() { return sectionId; }
    public int getSeatRow() { return seatRow; }
    public int getSeatNumber() { return seatNumber; }
    public SeatStatus getStatus() { return status; }
    public UUID getHoldId() { return holdId; }
    // Luật: chỉ ghế đang trống mới giữ được
    public void hold(UUID holdId) {
        if (status != SeatStatus.AVAILABLE) {
            throw new BusinessRuleException("Ghế " + id + " không còn trống");
        }
        this.status = SeatStatus.HELD;
        this.holdId = holdId;
    }
}