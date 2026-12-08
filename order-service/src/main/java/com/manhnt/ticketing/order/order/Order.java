package com.manhnt.ticketing.order.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.*;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    private UUID id;

    private Long eventId;
    private UUID holdId;
    private String customerEmail;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    private BigDecimal totalAmount;
    private Instant createdAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
    }

    Order(Long eventId, UUID holdId, String customerEmail) {
        this.id = UUID.randomUUID();
        this.eventId = eventId;
        this.holdId = holdId;
        this.customerEmail = customerEmail;
        this.status = OrderStatus.PENDING;
        this.totalAmount = BigDecimal.ZERO;
        this.createdAt = Instant.now();
    }

    // Thêm một ghế vào đơn: tổng tiền luôn được cộng cùng lúc, không ai quên được
    void addItem(Long seatId, Long sectionId, BigDecimal price) {
        items.add(new OrderItem(this, seatId, sectionId, price));
        totalAmount = totalAmount.add(price);
    }

    public UUID getId() { return id; }
    public Long getEventId() { return eventId; }
    public UUID getHoldId() { return holdId; }
    public String getCustomerEmail() { return customerEmail; }
    public OrderStatus getStatus() { return status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public Instant getCreatedAt() { return createdAt; }
    public List<OrderItem> getItems() { return items; }
}