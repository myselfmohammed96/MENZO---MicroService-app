package com.menzo.Product_Service.stock;

import com.menzo.Product_Service.repository.stock.StockReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/** Puts stock back for checkouts that were abandoned (order-service normally releases explicitly; this is the safety net). */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockMaintenanceJob {

    private final StockReservationRepository reservations;
    private final StockService stock;
    private final Clock clock;

    @Scheduled(fixedDelayString = "PT2M", initialDelayString = "PT1M")
    public void releaseExpired() {
        try {
            for (String ref : reservations.findExpiredCheckouts(LocalDateTime.now(clock), PageRequest.of(0, 200))) {
                try {
                    int n = stock.release(ref);
                    log.info("Expired stock hold {} released ({} lines)", ref, n);
                } catch (RuntimeException e) {
                    log.error("Could not release expired stock hold {}", ref, e);
                }
            }
        } catch (RuntimeException e) {
            log.error("Stock hold cleanup failed", e);
        }
    }
}
