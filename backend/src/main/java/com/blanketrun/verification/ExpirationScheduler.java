package com.blanketrun.verification;

import com.blanketrun.claim.ClaimRepository;
import com.blanketrun.claim.ClaimService;
import com.blanketrun.claim.InventoryClaim;
import com.blanketrun.delivery.Delivery;
import com.blanketrun.delivery.DeliveryRepository;
import com.blanketrun.delivery.DeliveryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Idempotent 24-hour expiration processor using GSI_EXPIRY (zero table scans).
 */
@Component
public class ExpirationScheduler {

    private static final Logger log = LoggerFactory.getLogger(ExpirationScheduler.class);

    private final DeliveryRepository deliveryRepository;
    private final DeliveryService deliveryService;
    private final ClaimRepository claimRepository;
    private final ClaimService claimService;

    public ExpirationScheduler(
            DeliveryRepository deliveryRepository,
            DeliveryService deliveryService,
            ClaimRepository claimRepository,
            ClaimService claimService
    ) {
        this.deliveryRepository = deliveryRepository;
        this.deliveryService = deliveryService;
        this.claimRepository = claimRepository;
        this.claimService = claimService;
    }

    @Scheduled(fixedDelayString = "${app.expiration.poll-interval-ms:60000}")
    public void processExpiredAllocations() {
        String now = Instant.now().toString();
        int expiredDeliveries = 0;
        int expiredClaims = 0;

        List<Delivery> deliveries = deliveryRepository.findExpiredByStatus("PENDING_DELIVERY", now);
        for (Delivery delivery : deliveries) {
            if (deliveryService.expireDeliveryIdempotently(delivery)) {
                expiredDeliveries++;
            }
        }

        List<InventoryClaim> claims = claimRepository.findExpiredByStatus("APPROVED_PENDING_DELIVERY", now);
        for (InventoryClaim claim : claims) {
            if (claimService.expireClaimIdempotently(claim)) {
                expiredClaims++;
            }
        }

        if (expiredDeliveries > 0 || expiredClaims > 0) {
            log.info("Expiration sweep completed: {} delivery(ies), {} claim(s) expired",
                    expiredDeliveries, expiredClaims);
        }
    }
}
