package com.blanketrun.notification;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
public class Notification {

    private String userId;
    private String notificationId;
    private String type; // NEW_REQUEST | OFFER_RECEIVED | DELIVERY_VERIFIED | CLAIM_REQUEST | CLAIM_APPROVED | EXPIRED
    private String title;
    private String message;
    private String referenceId;
    private Boolean read;
    private String createdAt;
    private Long ttlEpoch;

    public Notification() {
    }

    @DynamoDbPartitionKey
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    @DynamoDbSortKey
    public String getNotificationId() { return notificationId; }
    public void setNotificationId(String notificationId) { this.notificationId = notificationId; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getReferenceId() { return referenceId; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }

    public Boolean getRead() { return read; }
    public void setRead(Boolean read) { this.read = read; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public Long getTtlEpoch() { return ttlEpoch; }
    public void setTtlEpoch(Long ttlEpoch) { this.ttlEpoch = ttlEpoch; }
}
