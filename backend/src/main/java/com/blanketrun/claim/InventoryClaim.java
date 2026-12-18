package com.blanketrun.claim;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondaryPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondarySortKey;

@DynamoDbBean
public class InventoryClaim {

    private String claimId;
    private String inventoryId;
    private String organizerId;
    private String volunteerId;
    private String title;
    private Integer amount;
    private String status; // PENDING_APPROVAL | APPROVED_PENDING_DELIVERY | COMPLETED | REJECTED | EXPIRED
    private String codeHash;
    private String volunteerCode;
    private Integer failedAttempts;
    private String expiresAt;
    private String expiredProcessedAt;
    private String verifiedAt;
    private String createdAt;
    private Long ttlEpoch;

    public InventoryClaim() {
    }

    @DynamoDbPartitionKey
    public String getClaimId() { return claimId; }
    public void setClaimId(String claimId) { this.claimId = claimId; }

    public String getInventoryId() { return inventoryId; }
    public void setInventoryId(String inventoryId) { this.inventoryId = inventoryId; }

    @DynamoDbSecondaryPartitionKey(indexNames = "GSI_ORGANIZER")
    public String getOrganizerId() { return organizerId; }
    public void setOrganizerId(String organizerId) { this.organizerId = organizerId; }

    @DynamoDbSecondaryPartitionKey(indexNames = "GSI_VOLUNTEER")
    public String getVolunteerId() { return volunteerId; }
    public void setVolunteerId(String volunteerId) { this.volunteerId = volunteerId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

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

    @DynamoDbSecondarySortKey(indexNames = "GSI_EXPIRY")
    public String getExpiresAt() { return expiresAt; }
    public void setExpiresAt(String expiresAt) { this.expiresAt = expiresAt; }

    public String getExpiredProcessedAt() { return expiredProcessedAt; }
    public void setExpiredProcessedAt(String expiredProcessedAt) { this.expiredProcessedAt = expiredProcessedAt; }

    public String getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(String verifiedAt) { this.verifiedAt = verifiedAt; }

    @DynamoDbSecondarySortKey(indexNames = {"GSI_ORGANIZER", "GSI_VOLUNTEER"})
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public Long getTtlEpoch() { return ttlEpoch; }
    public void setTtlEpoch(Long ttlEpoch) { this.ttlEpoch = ttlEpoch; }
}
