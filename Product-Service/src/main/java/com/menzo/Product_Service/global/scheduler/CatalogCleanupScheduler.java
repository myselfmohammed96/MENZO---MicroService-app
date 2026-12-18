package com.menzo.Product_Service.global.scheduler;

import com.menzo.Product_Service.product.service.DraftService;
import com.menzo.Product_Service.product.service.StagedImageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Removes in small batches, hourly:
 * - expired staged uploads (and their files)
 * - expired drafts
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogCleanupScheduler {

    private static final int BATCH = 200;

    private final StagedImageService stagedImages;
    private final DraftService drafts;


    /**
     * Purge staged images & drafts, every hour
     */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
    public void run() {
        try {
            int total = 0;
            int n;
            do {
                n = stagedImages.purgeExpired(BATCH);
                total += n;
            } while (n == BATCH);
            int d = drafts.purgeExpired(BATCH);
            if (total + d > 0) {
                log.info("Catalog cleanup: {} staged images, {} drafts removed", total, d);
            }
        } catch (RuntimeException e) {
            log.error("Catalog cleanup failed", e);
        }
    }
}
