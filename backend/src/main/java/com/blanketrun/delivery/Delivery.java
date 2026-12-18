package com.blanketrun.delivery;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondaryPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondarySortKey;

@DynamoDbBean
public class Delivery {

    private String deliveryId;
    private String requestId;
    private String organizerId;
    private String volunteerId;
    private String volunteerName;
    private String volunteerPhone;
    private String volunteerLocation;
    private String title;
    private String org;
    private Integer amount;
    private String status; // PENDING_DELIVERY | COMPLETED | EXPIRED | WITHDRAWN
    private String codeHash;
    private String volunteerCode;
    private Integer failedAttempts;
    private String statusCreatedAt; // "<status>#<createdAt>" for GSI_ORGANIZER
    private String expiresAt;
    private String expiredProcessedAt;
    private String verifiedAt;
    private String createdAt;
    private Long ttlEpoch;

    public Delivery() {
    }

    @DynamoDbPartitionKey
    public String getDeliveryId() { return deliveryId; }
    public void setDeliveryId(String deliveryId) { this.deliveryId = deliveryId; }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    @DynamoDbSecondaryPartitionKey(indexNames = "GSI_ORGANIZER")
    public String getOrganizerId() { return organizerId; }
    public void setOrganizerId(String organizerId) { this.organizerId = organizerId; }

    @DynamoDbSecondaryPartitionKey(indexNames = "GSI_VOLUNTEER")
    public String getVolunteerId() { return volunteerId; }
    public void setVolunteerId(String volunteerId) { this.volunteerId = volunteerId; }

    public String getVolunteerName() { return volunteerName; }
    public void setVolunteerName(String volunteerName) { this.volunteerName = volunteerName; }

    public String getVolunteerPhone() { return volunteerPhone; }
    public void setVolunteerPhone(String volunteerPhone) { this.volunteerPhone = volunteerPhone; }

    public String getVolunteerLocation() { return volunteerLocation; }
    public void setVolunteerLocation(String volunteerLocation) { this.volunteerLocation = volunteerLocation; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getOrg() { return org; }
    public void setOrg(String org) { this.org = org; }

    public Integer getAmount() { return amount; }
    public void setAmount(Integer amount) { this.amount = amount; }

    @DynamoDbSecondaryPartitionKey(indexNames = "GSI_EXPIRY")
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCodeHash() { return codeHash; }
    public void setCodeHash(String codeHash) { this.codeHash = codeHash; }

    public String getVolunteerCode() { return volunteerCode; }
    public void setVolunteerCode(String volunteerCode) { this.volunteerCode = volunteerCode; }

    public Integer getFailedAttempts() { return failedAttempts; }
    public void setFailedAttempts(Integer failedAttempts) { this.failedAttempts = failedAttempts; }

    @DynamoDbSecondarySortKey(indexNames = "GSI_ORGANIZER")
    public String getStatusCreatedAt() { return statusCreatedAt; }
    public void setStatusCreatedAt(String statusCreatedAt) { this.statusCreatedAt = statusCreatedAt; }

    @DynamoDbSecondarySortKey(indexNames = "GSI_EXPIRY")
    public String getExpiresAt() { return expiresAt; }
    public void setExpiresAt(String expiresAt) { this.expiresAt = expiresAt; }

    public String getExpiredProcessedAt() { return expiredProcessedAt; }
    public void setExpiredProcessedAt(String expiredProcessedAt) { this.expiredProcessedAt = expiredProcessedAt; }

    public String getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(String verifiedAt) { this.verifiedAt = verifiedAt; }

    @DynamoDbSecondarySortKey(indexNames = "GSI_VOLUNTEER")
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public Long getTtlEpoch() { return ttlEpoch; }
    public void setTtlEpoch(Long ttlEpoch) { this.ttlEpoch = ttlEpoch; }
}
