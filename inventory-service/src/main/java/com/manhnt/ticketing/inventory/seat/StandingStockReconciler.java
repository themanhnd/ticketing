package com.manhnt.ticketing.inventory.seat;

import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class StandingStockReconciler {

    private static final Logger log = LoggerFactory.getLogger(StandingStockReconciler.class);

    private final SectionStockRepository stockRepository;
    private final StandingStockGate gate;
    private final Map<Long, Integer> lastDrift = new HashMap<>();   // độ lệch thấy ở lần trước

    public StandingStockReconciler(SectionStockRepository stockRepository, StandingStockGate gate) {
        this.stockRepository = stockRepository;
        this.gate = gate;
    }

    @Scheduled(initialDelayString = "${ticketing.stock.reconcile-interval:60s}",
            fixedDelayString = "${ticketing.stock.reconcile-interval:60s}")
    public void reconcile() {
        for (SectionStock stock : stockRepository.findAll()) {
            Long sectionId = stock.getSectionId();
            Integer inRedis = gate.current(sectionId);
            if (inRedis == null) {
                gate.load(sectionId, stock.getRemaining());   // mất key thì nạp lại
                lastDrift.remove(sectionId);
                continue;
            }

            int drift = stock.getRemaining() - inRedis;
            if (drift == 0) {
                lastDrift.remove(sectionId);
                continue;
            }

            Integer previous = lastDrift.put(sectionId, drift);
            if (previous != null && previous == drift) {
                gate.adjust(sectionId, drift);
                lastDrift.remove(sectionId);
                log.warn("Khu {} lệch {} vé hai lần liên tiếp, đã sửa Redis theo PostgreSQL", sectionId, drift);
            } else {
                log.info("Khu {} đang lệch {} vé, chờ kiểm tra lại", sectionId, drift);
            }
        }
    }
}