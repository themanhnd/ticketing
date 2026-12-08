package com.manhnt.ticketing.order.order;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.manhnt.ticketing.order.client.EventClient;
import com.manhnt.ticketing.order.client.EventInfo;
import com.manhnt.ticketing.order.client.HoldInfo;
import com.manhnt.ticketing.order.client.InventoryClient;
import com.manhnt.ticketing.order.client.SectionInfo;
import com.manhnt.ticketing.order.common.BusinessRuleException;
import com.manhnt.ticketing.order.common.ResourceNotFoundException;

@Service
public class OrderService {

    private final EventClient eventClient;
    private final InventoryClient inventoryClient;
    private final OrderRepository orderRepository;

    public OrderService(EventClient eventClient, InventoryClient inventoryClient,
                        OrderRepository orderRepository) {
        this.eventClient = eventClient;
        this.inventoryClient = inventoryClient;
        this.orderRepository = orderRepository;
    }

    // KHÔNG @Transactional: hai lời gọi mạng không được giữ kết nối DB (bài học 3b)
    public OrderResponse create(CreateOrderRequest request) {
        // 1. Hỏi event-service: bảng giá theo khu. Chỉ ĐỌC, không làm thay đổi gì
        EventInfo event = eventClient.getEvent(request.eventId());
        if (!"ON_SALE".equals(event.status())) {
            throw new BusinessRuleException("Sự kiện " + request.eventId() + " chưa mở bán");
        }
        Map<Long, BigDecimal> priceBySection = event.sections().stream()
                .collect(Collectors.toMap(SectionInfo::id, SectionInfo::price));

        // 2. Nhờ inventory-service giữ ghế. Từ đây trở đi đã có THAY ĐỔI ở service khác
        HoldInfo hold = inventoryClient.createHold(request.eventId(), request.seatIds());

        // 3. Tính tiền: mỗi ghế lấy giá của khu nó thuộc về
        Order order = new Order(request.eventId(), hold.holdId(), request.customerEmail());
        for (HoldInfo.HeldSeat seat : hold.seats()) {
            BigDecimal price = priceBySection.get(seat.sectionId());
            if (price == null) {
                // Không bao giờ nên xảy ra: inventory và event lệch dữ liệu
                throw new IllegalStateException("Không có giá cho khu " + seat.sectionId());
            }
            order.addItem(seat.seatId(), seat.sectionId(), price);
        }

        // 4. Lưu đơn (save() tự mở một transaction ngắn, chỉ bao câu INSERT)
        orderRepository.save(order);
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(UUID id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn " + id));
        return OrderResponse.from(order);   // đọc items trong transaction, tránh lỗi lazy
    }
}