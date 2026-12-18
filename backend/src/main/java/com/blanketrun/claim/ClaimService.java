package com.blanketrun.claim;

import com.blanketrun.claim.dto.ClaimResponse;
import com.blanketrun.claim.dto.CreateClaimDto;
import com.blanketrun.common.CodeSecurityUtil;
import com.blanketrun.common.ConflictException;
import com.blanketrun.common.DynamoDbTableNames;
import com.blanketrun.common.ForbiddenException;
import com.blanketrun.common.ResourceNotFoundException;
import com.blanketrun.common.TooManyAttemptsException;
import com.blanketrun.delivery.dto.VerifyCodeDto;
import com.blanketrun.inventory.InventoryItem;
import com.blanketrun.inventory.InventoryRepository;
import com.blanketrun.notification.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import software.amazon.awssdk.services.dynamodb.model.Update;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ClaimService {

    private static final Logger log = LoggerFactory.getLogger(ClaimService.class);
    private static final int MAX_VERIFY_ATTEMPTS = 5;
    private static final int MAX_TX_RETRIES = 3;

    private final DynamoDbClient dynamoDbClient;
    private final DynamoDbTableNames tables;
    private final InventoryRepository inventoryRepository;
    private final ClaimRepository claimRepository;
    private final CodeSecurityUtil codeSecurityUtil;
    private final NotificationService notificationService;

    public ClaimService(
            DynamoDbClient dynamoDbClient,
            DynamoDbTableNames tables,
            InventoryRepository inventoryRepository,
            ClaimRepository claimRepository,
            CodeSecurityUtil codeSecurityUtil,
            NotificationService notificationService
    ) {
        this.dynamoDbClient = dynamoDbClient;
        this.tables = tables;
        this.inventoryRepository = inventoryRepository;
        this.claimRepository = claimRepository;
        this.codeSecurityUtil = codeSecurityUtil;
        this.notificationService = notificationService;
    }

    public ClaimResponse submitClaim(String inventoryId, String organizerId, CreateClaimDto dto) {
        InventoryItem item = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));

        if (!"ACTIVE".equals(item.getStatus()) || item.getAmount() == null || item.getAmount() < dto.amount()) {
            throw new ConflictException("Requested claim quantity exceeds available inventory");
        }

        String now = Instant.now().toString();
        String claimId = "clm_" + UUID.randomUUID();

        InventoryClaim claim = new InventoryClaim();
        claim.setClaimId(claimId);
        claim.setInventoryId(inventoryId);
        claim.setOrganizerId(organizerId);
        claim.setVolunteerId(item.getVolunteerId());
        claim.setTitle(item.getTitle());
        claim.setAmount(dto.amount());
        claim.setStatus("PENDING_APPROVAL");
        claim.setFailedAttempts(0);
        claim.setCreatedAt(now);

        claimRepository.save(claim);

        notificationService.notifyUser(
                item.getVolunteerId(),
                "CLAIM_REQUEST",
                "New inventory claim request",
                "An organizer requested " + dto.amount() + "x " + item.getTitle() + ".",
                claimId
        );

        return ClaimResponse.from(claim, null);
    }

    public ClaimResponse markClaimDelivered(String claimId, String organizerId) {
        InventoryClaim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));

        if (!claim.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenException("Only the claiming organizer can mark this claim delivered");
        }
        if (!"APPROVED_PENDING_DELIVERY".equals(claim.getStatus())) {
            throw new ConflictException("Claim must be approved before marking delivered");
        }

        claim.setStatus("COMPLETED");
        claim.setVerifiedAt(Instant.now().toString());
        claimRepository.save(claim);

        notificationService.notifyUser(
                claim.getVolunteerId(),
                "CLAIM_COMPLETED",
                "Inventory claim delivered",
                "Organizer marked pickup of " + claim.getAmount() + "x " + claim.getTitle() + " as delivered.",
                claimId
        );

        return ClaimResponse.from(claim, null);
    }

    public ClaimResponse approveClaim(String claimId, String volunteerId) {
        for (int attempt = 0; attempt < MAX_TX_RETRIES; attempt++) {
            InventoryClaim claim = claimRepository.findById(claimId)
                    .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));

            if (!claim.getVolunteerId().equals(volunteerId)) {
                throw new ForbiddenException("Only the owning volunteer can approve this claim");
            }
            if (!"PENDING_APPROVAL".equals(claim.getStatus())) {
                throw new ConflictException("Claim is not awaiting approval (status: " + claim.getStatus() + ")");
            }

            InventoryItem item = inventoryRepository.findById(claim.getInventoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));

            int qty = claim.getAmount();
            if (!"ACTIVE".equals(item.getStatus()) || item.getAmount() == null || item.getAmount() < qty) {
                throw new ConflictException("Insufficient inventory available to approve claim");
            }

            Instant now = Instant.now();
            Instant expiresAt = now.plus(24, ChronoUnit.HOURS);
            String plainCode = codeSecurityUtil.generateSixDigitCode();
            String codeHash = codeSecurityUtil.hashCode(plainCode);
            boolean depletesAll = item.getAmount() == qty;

            Update inventoryUpdate = Update.builder()
                    .tableName(tables.inventory())
                    .key(Map.of("inventoryId", s(item.getInventoryId())))
                    .updateExpression(depletesAll
                            ? "SET amount = :zero, #status = :depleted, updatedAt = :now"
                            : "SET amount = amount - :qty, updatedAt = :now")
                    .conditionExpression(depletesAll
                            ? "attribute_exists(inventoryId) AND #status = :active AND amount = :qty"
                            : "attribute_exists(inventoryId) AND #status = :active AND amount > :qty")
                    .expressionAttributeNames(Map.of("#status", "status"))
                    .expressionAttributeValues(depletesAll
                            ? Map.of(
                                    ":zero", n(0),
                                    ":depleted", s("DEPLETED"),
                                    ":now", s(now.toString()),
                                    ":active", s("ACTIVE"),
                                    ":qty", n(qty))
                            : Map.of(
                                    ":qty", n(qty),
                                    ":now", s(now.toString()),
                                    ":active", s("ACTIVE")))
                    .build();

            Update claimUpdate = Update.builder()
                    .tableName(tables.claims())
                    .key(Map.of("claimId", s(claimId)))
                    .updateExpression("SET #status = :approved, codeHash = :codeHash, volunteerCode = :vCode, expiresAt = :expiresAt, ttlEpoch = :ttl")
                    .conditionExpression("#status = :pendingApproval")
                    .expressionAttributeNames(Map.of("#status", "status"))
                    .expressionAttributeValues(Map.of(
                            ":approved", s("APPROVED_PENDING_DELIVERY"),
                            ":codeHash", s(codeHash),
                            ":vCode", s(plainCode),
                            ":expiresAt", s(expiresAt.toString()),
                            ":ttl", n(expiresAt.plus(7, ChronoUnit.DAYS).getEpochSecond()),
                            ":pendingApproval", s("PENDING_APPROVAL")))
                    .build();

            try {
                dynamoDbClient.transactWriteItems(TransactWriteItemsRequest.builder()
                        .transactItems(
                                TransactWriteItem.builder().update(inventoryUpdate).build(),
                                TransactWriteItem.builder().update(claimUpdate).build()
                        )
                        .build());

                notificationService.notifyUser(
                        claim.getOrganizerId(),
                        "CLAIM_APPROVED",
                        "Inventory claim approved",
                        "Your claim for " + qty + "x " + claim.getTitle() + " was approved!",
                        claimId
                );

                InventoryClaim updated = claimRepository.findById(claimId).orElseThrow();
                return ClaimResponse.from(updated, plainCode);
            } catch (TransactionCanceledException ex) {
                log.debug("Concurrent claim approval conflict on {} (attempt {})", claimId, attempt + 1);
            }
        }

        throw new ConflictException("Concurrent inventory update prevented claim approval");
    }

    public ClaimResponse rejectClaim(String claimId, String volunteerId) {
        InventoryClaim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));

        if (!claim.getVolunteerId().equals(volunteerId)) {
            throw new ForbiddenException("Only the owning volunteer can reject this claim");
        }
        if (!"PENDING_APPROVAL".equals(claim.getStatus())) {
            throw new ConflictException("Only pending claims can be rejected");
        }

        claim.setStatus("REJECTED");
        claimRepository.save(claim);

        notificationService.notifyUser(
                claim.getOrganizerId(),
                "CLAIM_REJECTED",
                "Inventory claim declined",
                "Your claim for " + claim.getTitle() + " was declined by the volunteer.",
                claimId
        );

        return ClaimResponse.from(claim, null);
    }

    public ClaimResponse withdrawClaim(String claimId, String organizerId) {
        InventoryClaim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));

        if (!claim.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenException("You can only withdraw your own claims");
        }

        if ("PENDING_APPROVAL".equals(claim.getStatus())) {
            claim.setStatus("WITHDRAWN");
            claimRepository.save(claim);
            return ClaimResponse.from(claim, null);
        }

        if (!"APPROVED_PENDING_DELIVERY".equals(claim.getStatus())) {
            throw new ConflictException("Claim cannot be withdrawn in status: " + claim.getStatus());
        }

        String now = Instant.now().toString();
        Update claimUpdate = Update.builder()
                .tableName(tables.claims())
                .key(Map.of("claimId", s(claimId)))
                .updateExpression("SET #status = :withdrawn")
                .conditionExpression("#status = :approved")
                .expressionAttributeNames(Map.of("#status", "status"))
                .expressionAttributeValues(Map.of(
                        ":withdrawn", s("WITHDRAWN"),
                        ":approved", s("APPROVED_PENDING_DELIVERY")))
                .build();

        Update inventoryUpdate = Update.builder()
                .tableName(tables.inventory())
                .key(Map.of("inventoryId", s(claim.getInventoryId())))
                .updateExpression("SET amount = amount + :qty, #status = :active, updatedAt = :now")
                .conditionExpression("#status <> :deleted")
                .expressionAttributeNames(Map.of("#status", "status"))
                .expressionAttributeValues(Map.of(
                        ":qty", n(claim.getAmount()),
                        ":active", s("ACTIVE"),
                        ":now", s(now),
                        ":deleted", s("DELETED")))
                .build();

        try {
            dynamoDbClient.transactWriteItems(TransactWriteItemsRequest.builder()
                    .transactItems(
                            TransactWriteItem.builder().update(claimUpdate).build(),
                            TransactWriteItem.builder().update(inventoryUpdate).build()
                    )
                    .build());
        } catch (TransactionCanceledException ex) {
            throw new ConflictException("Claim could not be withdrawn due to state conflict");
        }

        InventoryClaim updated = claimRepository.findById(claimId).orElseThrow();
        return ClaimResponse.from(updated, null);
    }

    public ClaimResponse verifyClaimDelivery(String claimId, String organizerId, VerifyCodeDto dto) {
        InventoryClaim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));

        if (!claim.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenException("Only the claiming organizer can verify delivery");
        }
        if (!"APPROVED_PENDING_DELIVERY".equals(claim.getStatus())) {
            throw new ConflictException("Claim is not awaiting delivery verification");
        }
        if (Instant.parse(claim.getExpiresAt()).isBefore(Instant.now())) {
            throw new ConflictException("Claim confirmation code has expired");
        }

        int attempts = claim.getFailedAttempts() != null ? claim.getFailedAttempts() : 0;
        if (attempts >= MAX_VERIFY_ATTEMPTS) {
            throw new TooManyAttemptsException("Too many failed verification attempts; claim locked");
        }

        if (!codeSecurityUtil.matches(dto.code(), claim.getCodeHash())) {
            claim.setFailedAttempts(attempts + 1);
            claimRepository.save(claim);
            throw new IllegalArgumentException("Invalid claim confirmation code");
        }

        claim.setStatus("COMPLETED");
        claim.setVerifiedAt(Instant.now().toString());
        claimRepository.save(claim);

        notificationService.notifyUser(
                claim.getVolunteerId(),
                "CLAIM_COMPLETED",
                "Inventory claim completed",
                "Organizer confirmed pickup of " + claim.getAmount() + "x " + claim.getTitle() + ".",
                claimId
        );

        return ClaimResponse.from(claim, null);
    }

    public boolean expireClaimIdempotently(InventoryClaim claim) {
        String now = Instant.now().toString();
        Update claimUpdate = Update.builder()
                .tableName(tables.claims())
                .key(Map.of("claimId", s(claim.getClaimId())))
                .updateExpression("SET #status = :expired, expiredProcessedAt = :now")
                .conditionExpression("#status = :approved")
                .expressionAttributeNames(Map.of("#status", "status"))
                .expressionAttributeValues(Map.of(
                        ":expired", s("EXPIRED"),
                        ":now", s(now),
                        ":approved", s("APPROVED_PENDING_DELIVERY")))
                .build();

        Update inventoryUpdate = Update.builder()
                .tableName(tables.inventory())
                .key(Map.of("inventoryId", s(claim.getInventoryId())))
                .updateExpression("SET amount = amount + :qty, #status = :active, updatedAt = :now")
                .conditionExpression("#status <> :deleted")
                .expressionAttributeNames(Map.of("#status", "status"))
                .expressionAttributeValues(Map.of(
                        ":qty", n(claim.getAmount()),
                        ":active", s("ACTIVE"),
                        ":now", s(now),
                        ":deleted", s("DELETED")))
                .build();

        try {
            dynamoDbClient.transactWriteItems(TransactWriteItemsRequest.builder()
                    .transactItems(
                            TransactWriteItem.builder().update(claimUpdate).build(),
                            TransactWriteItem.builder().update(inventoryUpdate).build()
                    )
                    .build());
            return true;
        } catch (TransactionCanceledException ex) {
            log.debug("Claim {} already processed; skipping", claim.getClaimId());
            return false;
        }
    }

    public List<ClaimResponse> getMyClaims(String organizerId) {
        return claimRepository.findByOrganizerId(organizerId).stream()
                .map(c -> ClaimResponse.from(c, null))
                .toList();
    }

    public List<ClaimResponse> getIncomingClaims(String volunteerId) {
        return claimRepository.findByVolunteerId(volunteerId).stream()
                .map(c -> ClaimResponse.from(c, "APPROVED_PENDING_DELIVERY".equals(c.getStatus()) ? c.getVolunteerCode() : null))
                .toList();
    }

    private static AttributeValue s(String val) {
        return AttributeValue.builder().s(val).build();
    }

    private static AttributeValue n(long val) {
        return AttributeValue.builder().n(String.valueOf(val)).build();
    }
}
