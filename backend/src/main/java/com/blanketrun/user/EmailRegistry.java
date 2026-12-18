package com.blanketrun.user;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;

/**
 * Sentinel registry table guaranteeing atomic email uniqueness across concurrent registrations.
 */
@DynamoDbBean
public class EmailRegistry {

    private String email;
    private String userId;
    private String createdAt;

    public EmailRegistry() {
    }

    public EmailRegistry(String email, String userId, String createdAt) {
        this.email = email;
        this.userId = userId;
        this.createdAt = createdAt;
    }

    @DynamoDbPartitionKey
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
