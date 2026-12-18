package com.blanketrun.delivery;

import com.blanketrun.common.CodeSecurityUtil;
import com.blanketrun.common.ConflictException;
import com.blanketrun.common.DynamoDbTableNames;
import com.blanketrun.common.ForbiddenException;
import com.blanketrun.common.ResourceNotFoundException;
import com.blanketrun.common.TooManyAttemptsException;
import com.blanketrun.delivery.dto.AcceptRequestDto;
import com.blanketrun.delivery.dto.DeliveryResponse;
import com.blanketrun.delivery.dto.VerifyCodeDto;
import com.blanketrun.notification.NotificationService;
import com.blanketrun.request.RequestRepository;
import com.blanketrun.request.ResourceRequest;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DeliveryService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryService.class);
    private static final int MAX_VERIFY_ATTEMPTS = 5;
    private static final int MAX_TX_RETRIES = 3;

    private final DynamoDbClient dynamoDbClient;
    private final DynamoDbTableNames tables;
    private final RequestRepository requestRepository;
    private final DeliveryRepository deliveryRepository;
    private final UserRepository userRepository;
    private final CodeSecurityUtil codeSecurityUtil;
    private final NotificationService notificationService;

    public DeliveryService(
            DynamoDbClient dynamoDbClient,
            DynamoDbTableNames tables,
            RequestRepository requestRepository,
            DeliveryRepository deliveryRepository,
            UserRepository userRepository,
            CodeSecurityUtil codeSecurityUtil,
            NotificationService notificationService
    ) {
        this.dynamoDbClient = dynamoDbClient;
        this.tables = tables;
        this.requestRepository = requestRepository;
        this.deliveryRepository = deliveryRepository;
        this.userRepository = userRepository;
        this.codeSecurityUtil = codeSecurityUtil;
        this.notificationService = notificationService;
    }

    /**
     * Step 1: Volunteer submits an offer (PENDING_APPROVAL) for an organizer's request.
     */
    public DeliveryResponse acceptRequest(String requestId, String volunteerId, AcceptRequestDto dto) {
        ResourceRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));

        if (!"PENDING".equals(req.getStatus())) {
            throw new ConflictException("Request is no longer accepting offers (status: " + req.getStatus() + ")");
        }
        if (req.getAmount() == null || req.getAmount() < dto.amount()) {
            throw new ConflictException("Requested quantity (" + dto.amount() + ") exceeds remaining amount (" + req.getAmount() + ")");
        }

        String now = Instant.now().toString();
        String deliveryId = "del_" + UUID.randomUUID();
        User volunteer = userRepository.findById(volunteerId).orElse(null);

        Delivery delivery = new Delivery();
        delivery.setDeliveryId(deliveryId);
        delivery.setRequestId(requestId);
        delivery.setOrganizerId(req.getOrganizerId());
        delivery.setVolunteerId(volunteerId);
        if (volunteer != null) {
            delivery.setVolunteerName(volunteer.getName());
            delivery.setVolunteerPhone(volunteer.getPhone());
            delivery.setVolunteerLocation(volunteer.getLocation());
        }
        delivery.setTitle(req.getTitle());
        delivery.setOrg(req.getOrg());
        delivery.setAmount(dto.amount());
        delivery.setStatus("PENDING_APPROVAL");
        delivery.setFailedAttempts(0);
        delivery.setStatusCreatedAt("PENDING_APPROVAL#" + now);
        delivery.setCreatedAt(now);

        deliveryRepository.save(delivery);

        notificationService.notifyUser(
                req.getOrganizerId(),
                "OFFER_RECEIVED",
                "New volunteer offer",
                "A volunteer offered " + dto.amount() + "x " + req.getTitle() + " (awaiting your approval).",
                deliveryId
        );

        return DeliveryResponse.from(delivery, null, req.getAmount());
    }

    /**
     * Step 2a: Organizer approves a volunteer offer, atomically reserving quantity and generating the 6-digit code.
     */
    public DeliveryResponse approveOffer(String deliveryId, String organizerId) {
        for (int attempt = 0; attempt < MAX_TX_RETRIES; attempt++) {
            Delivery delivery = deliveryRepository.findById(deliveryId)
                    .orElseThrow(() -> new ResourceNotFoundException("Delivery offer not found"));

            if (!delivery.getOrganizerId().equals(organizerId)) {
                throw new ForbiddenException("Only the owning organizer can approve this offer");
            }
            if (!"PENDING_APPROVAL".equals(delivery.getStatus())) {
                throw new ConflictException("Offer is not awaiting approval (status: " + delivery.getStatus() + ")");
            }

            ResourceRequest req = requestRepository.findById(delivery.getRequestId())
                    .orElseThrow(() -> new ResourceNotFoundException("Request not found"));

            int qty = delivery.getAmount();
            if (!"PENDING".equals(req.getStatus()) || req.getAmount() == null || req.getAmount() < qty) {
                throw new ConflictException("Insufficient remaining request quantity (" + req.getAmount() + ") to approve " + qty);
            }

            Instant now = Instant.now();
            Instant expiresAt = now.plus(24, ChronoUnit.HOURS);
            String plainCode = codeSecurityUtil.generateSixDigitCode();
            String codeHash = codeSecurityUtil.hashCode(plainCode);
            boolean depletesAll = req.getAmount() == qty;
            int expectedRemaining = req.getAmount() - qty;

            Update requestUpdate = Update.builder()
                    .tableName(tables.requests())
                    .key(Map.of("requestId", s(req.getRequestId())))
                    .updateExpression(depletesAll
                            ? "SET amount = :zero, #status = :inProgress, updatedAt = :now"
                            : "SET amount = amount - :qty, updatedAt = :now")
                    .conditionExpression(depletesAll
                            ? "attribute_exists(requestId) AND #status = :pending AND amount = :qty"
                            : "attribute_exists(requestId) AND #status = :pending AND amount > :qty")
                    .expressionAttributeNames(Map.of("#status", "status"))
                    .expressionAttributeValues(depletesAll
                            ? Map.of(
                                    ":zero", n(0),
                                    ":inProgress", s("IN_PROGRESS"),
                                    ":now", s(now.toString()),
                                    ":pending", s("PENDING"),
                                    ":qty", n(qty))
                            : Map.of(
                                    ":qty", n(qty),
                                    ":now", s(now.toString()),
                                    ":pending", s("PENDING")))
                    .build();

            Update deliveryUpdate = Update.builder()
                    .tableName(tables.deliveries())
                    .key(Map.of("deliveryId", s(deliveryId)))
                    .updateExpression("SET #status = :pendingDelivery, statusCreatedAt = :sc, codeHash = :codeHash, volunteerCode = :vCode, expiresAt = :expiresAt, ttlEpoch = :ttl")
                    .conditionExpression("#status = :pendingApproval")
                    .expressionAttributeNames(Map.of("#status", "status"))
                    .expressionAttributeValues(Map.of(
                            ":pendingDelivery", s("PENDING_DELIVERY"),
                            ":sc", s("PENDING_DELIVERY#" + delivery.getCreatedAt()),
                            ":codeHash", s(codeHash),
                            ":vCode", s(plainCode),
                            ":expiresAt", s(expiresAt.toString()),
                            ":ttl", n(expiresAt.plus(7, ChronoUnit.DAYS).getEpochSecond()),
                            ":pendingApproval", s("PENDING_APPROVAL")))
                    .build();

            try {
                dynamoDbClient.transactWriteItems(TransactWriteItemsRequest.builder()
                        .transactItems(
                                TransactWriteItem.builder().update(requestUpdate).build(),
                                TransactWriteItem.builder().update(deliveryUpdate).build()
                        )
                        .build());

                notificationService.notifyUser(
                        delivery.getVolunteerId(),
                        "OFFER_APPROVED",
                        "Offer accepted!",
                        delivery.getOrg() + " accepted your offer of " + qty + "x " + delivery.getTitle() + ". Code: " + plainCode,
                        deliveryId
                );

                Delivery updated = deliveryRepository.findById(deliveryId).orElseThrow();
                // Do not leak confirmation code to the organizer in the HTTP response
                return DeliveryResponse.from(updated, null, expectedRemaining);
            } catch (TransactionCanceledException ex) {
                log.debug("Concurrent approve conflict on delivery {} (attempt {})", deliveryId, attempt + 1);
            }
        }

        throw new ConflictException("Request quantity changed concurrently; insufficient remaining items");
    }

    /**
     * Step 2b: Organizer rejects a pending volunteer offer.
     */
    public DeliveryResponse rejectOffer(String deliveryId, String organizerId) {
        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery offer not found"));

        if (!delivery.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenException("Only the owning organizer can reject this offer");
        }
        if (!"PENDING_APPROVAL".equals(delivery.getStatus())) {
            throw new ConflictException("Only pending offers can be rejected");
        }

        delivery.setStatus("REJECTED");
        delivery.setStatusCreatedAt("REJECTED#" + delivery.getCreatedAt());
        deliveryRepository.save(delivery);

        notificationService.notifyUser(
                delivery.getVolunteerId(),
                "OFFER_REJECTED",
                "Offer declined",
                delivery.getOrg() + " declined your offer for " + delivery.getTitle() + ".",
                deliveryId
        );

        return DeliveryResponse.from(delivery, null, null);
    }

    public DeliveryResponse withdrawDelivery(String deliveryId, String volunteerId) {
        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));

        if (!delivery.getVolunteerId().equals(volunteerId)) {
            throw new ForbiddenException("You can only withdraw your own delivery offers");
        }

        if ("PENDING_APPROVAL".equals(delivery.getStatus())) {
            delivery.setStatus("WITHDRAWN");
            delivery.setStatusCreatedAt("WITHDRAWN#" + delivery.getCreatedAt());
            deliveryRepository.save(delivery);
            return DeliveryResponse.from(delivery, null, null);
        }

        if (!"PENDING_DELIVERY".equals(delivery.getStatus())) {
            throw new ConflictException("Only pending deliveries can be withdrawn");
        }

        String now = Instant.now().toString();
        Update deliveryUpdate = Update.builder()
                .tableName(tables.deliveries())
                .key(Map.of("deliveryId", s(deliveryId)))
                .updateExpression("SET #status = :withdrawn, statusCreatedAt = :statusCreatedAt")
                .conditionExpression("#status = :pendingDelivery")
                .expressionAttributeNames(Map.of("#status", "status"))
                .expressionAttributeValues(Map.of(
                        ":withdrawn", s("WITHDRAWN"),
                        ":statusCreatedAt", s("WITHDRAWN#" + delivery.getCreatedAt()),
                        ":pendingDelivery", s("PENDING_DELIVERY")))
                .build();

        Update requestUpdate = Update.builder()
                .tableName(tables.requests())
                .key(Map.of("requestId", s(delivery.getRequestId())))
                .updateExpression("SET amount = amount + :qty, #status = :pending, updatedAt = :now")
                .conditionExpression("#status <> :cancelled AND #status <> :completed")
                .expressionAttributeNames(Map.of("#status", "status"))
                .expressionAttributeValues(Map.of(
                        ":qty", n(delivery.getAmount()),
                        ":pending", s("PENDING"),
                        ":now", s(now),
                        ":cancelled", s("CANCELLED"),
                        ":completed", s("COMPLETED")))
                .build();

        try {
            dynamoDbClient.transactWriteItems(TransactWriteItemsRequest.builder()
                    .transactItems(
                            TransactWriteItem.builder().update(deliveryUpdate).build(),
                            TransactWriteItem.builder().update(requestUpdate).build()
                    )
                    .build());
        } catch (TransactionCanceledException ex) {
            throw new ConflictException("Delivery could not be withdrawn due to state conflict");
        }

        Delivery updated = deliveryRepository.findById(deliveryId).orElseThrow();
        return DeliveryResponse.from(updated, null, null);
    }

    public DeliveryResponse verifyDelivery(String deliveryId, String organizerId, VerifyCodeDto dto) {
        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));

        if (!delivery.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenException("Only the owning organizer can verify this delivery");
        }
        if (!"PENDING_DELIVERY".equals(delivery.getStatus())) {
            throw new ConflictException("Delivery is not pending verification (status: " + delivery.getStatus() + ")");
        }
        if (Instant.parse(delivery.getExpiresAt()).isBefore(Instant.now())) {
            throw new ConflictException("Delivery confirmation code has expired");
        }

        int attempts = delivery.getFailedAttempts() != null ? delivery.getFailedAttempts() : 0;
        if (attempts >= MAX_VERIFY_ATTEMPTS) {
            throw new TooManyAttemptsException("Too many failed verification attempts; delivery locked");
        }

        if (!codeSecurityUtil.matches(dto.code(), delivery.getCodeHash())) {
            delivery.setFailedAttempts(attempts + 1);
            deliveryRepository.save(delivery);
            throw new IllegalArgumentException("Invalid delivery confirmation code");
        }

        String now = Instant.now().toString();
        delivery.setStatus("COMPLETED");
        delivery.setStatusCreatedAt("COMPLETED#" + delivery.getCreatedAt());
        delivery.setVerifiedAt(now);
        deliveryRepository.save(delivery);

        requestRepository.findById(delivery.getRequestId()).ifPresent(req -> {
            if (req.getAmount() != null && req.getAmount() == 0) {
                boolean anyOtherPending = deliveryRepository.findByOrganizerIdAndStatus(organizerId, "PENDING_DELIVERY")
                        .stream()
                        .anyMatch(d -> d.getRequestId().equals(req.getRequestId()));
                if (!anyOtherPending) {
                    req.setStatus("COMPLETED");
                    req.setUpdatedAt(now);
                    requestRepository.save(req);
                }
            }
        });

        notificationService.notifyUser(
                delivery.getVolunteerId(),
                "DELIVERY_VERIFIED",
                "Delivery confirmed",
                "Your delivery of " + delivery.getAmount() + "x " + delivery.getTitle() + " was confirmed!",
                deliveryId
        );

        return DeliveryResponse.from(delivery, null, null);
    }

    public DeliveryResponse markDelivered(String deliveryId, String organizerId) {
        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));

        if (!delivery.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenException("Only the owning organizer can mark this delivery as delivered");
        }
        if (!"PENDING_DELIVERY".equals(delivery.getStatus())) {
            throw new ConflictException("Delivery must be approved before marking delivered (status: " + delivery.getStatus() + ")");
        }

        String now = Instant.now().toString();
        delivery.setStatus("COMPLETED");
        delivery.setStatusCreatedAt("COMPLETED#" + delivery.getCreatedAt());
        delivery.setVerifiedAt(now);
        deliveryRepository.save(delivery);

        requestRepository.findById(delivery.getRequestId()).ifPresent(req -> {
            if (req.getAmount() != null && req.getAmount() == 0) {
                boolean anyOtherPending = deliveryRepository.findByOrganizerIdAndStatus(organizerId, "PENDING_DELIVERY")
                        .stream()
                        .anyMatch(d -> d.getRequestId().equals(req.getRequestId()));
                if (!anyOtherPending) {
                    req.setStatus("COMPLETED");
                    req.setUpdatedAt(now);
                    requestRepository.save(req);
                }
            }
        });

        notificationService.notifyUser(
                delivery.getVolunteerId(),
                "DELIVERY_VERIFIED",
                "Delivery completed",
                "Your delivery of " + delivery.getAmount() + "x " + delivery.getTitle() + " was marked delivered!",
                deliveryId
        );

        return DeliveryResponse.from(delivery, null, null);
    }

    public boolean expireDeliveryIdempotently(Delivery delivery) {
        String now = Instant.now().toString();
        Update deliveryUpdate = Update.builder()
                .tableName(tables.deliveries())
                .key(Map.of("deliveryId", s(delivery.getDeliveryId())))
                .updateExpression("SET #status = :expired, statusCreatedAt = :statusCreatedAt, expiredProcessedAt = :now")
                .conditionExpression("#status = :pendingDelivery")
                .expressionAttributeNames(Map.of("#status", "status"))
                .expressionAttributeValues(Map.of(
                        ":expired", s("EXPIRED"),
                        ":statusCreatedAt", s("EXPIRED#" + delivery.getCreatedAt()),
                        ":now", s(now),
                        ":pendingDelivery", s("PENDING_DELIVERY")))
                .build();

        Update requestUpdate = Update.builder()
                .tableName(tables.requests())
                .key(Map.of("requestId", s(delivery.getRequestId())))
                .updateExpression("SET amount = amount + :qty, #status = :pending, updatedAt = :now")
                .conditionExpression("#status <> :cancelled")
                .expressionAttributeNames(Map.of("#status", "status"))
                .expressionAttributeValues(Map.of(
                        ":qty", n(delivery.getAmount()),
                        ":pending", s("PENDING"),
                        ":now", s(now),
                        ":cancelled", s("CANCELLED")))
                .build();

        try {
            dynamoDbClient.transactWriteItems(TransactWriteItemsRequest.builder()
                    .transactItems(
                            TransactWriteItem.builder().update(deliveryUpdate).build(),
                            TransactWriteItem.builder().update(requestUpdate).build()
                    )
                    .build());

            notificationService.notifyUser(
                    delivery.getVolunteerId(),
                    "EXPIRED",
                    "Delivery offer expired",
                    "Your unconfirmed offer for " + delivery.getTitle() + " expired after 24 hours.",
                    delivery.getDeliveryId()
            );
            return true;
        } catch (TransactionCanceledException ex) {
            log.debug("Delivery {} already processed or request cancelled; skipping", delivery.getDeliveryId());
            return false;
        }
    }

    public List<DeliveryResponse> getMyDeliveries(String volunteerId) {
        return deliveryRepository.findByVolunteerId(volunteerId).stream()
                .map(d -> DeliveryResponse.from(
                        d,
                        "PENDING_DELIVERY".equals(d.getStatus()) ? d.getVolunteerCode() : null,
                        null))
                .toList();
    }

    public List<DeliveryResponse> getOngoingForOrganizer(String organizerId) {
        List<DeliveryResponse> result = new ArrayList<>();
        deliveryRepository.findByOrganizerIdAndStatus(organizerId, "PENDING_APPROVAL")
                .forEach(d -> result.add(DeliveryResponse.from(d, null, null)));
        deliveryRepository.findByOrganizerIdAndStatus(organizerId, "PENDING_DELIVERY")
                .forEach(d -> result.add(DeliveryResponse.from(d, null, null)));
        return result;
    }

    private static AttributeValue s(String val) {
        return AttributeValue.builder().s(val).build();
    }

    private static AttributeValue n(long val) {
        return AttributeValue.builder().n(String.valueOf(val)).build();
    }
}
