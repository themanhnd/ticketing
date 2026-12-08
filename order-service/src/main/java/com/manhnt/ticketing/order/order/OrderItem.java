package com.manhnt.ticketing.order.order;

import java.math.BigDecimal;

import jakarta.persistence.*;

@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    private Long seatId;
    private Long sectionId;
    private BigDecimal price;

    protected OrderItem() {
    }

    OrderItem(Order order, Long seatId, Long sectionId, BigDecimal price) {
        this.order = order;
        this.seatId = seatId;
        this.sectionId = sectionId;
        this.price = price;
    }

    public Long getId() { return id; }
    public Long getSeatId() { return seatId; }
    public Long getSectionId() { return sectionId; }
    public BigDecimal getPrice() { return price; }
}