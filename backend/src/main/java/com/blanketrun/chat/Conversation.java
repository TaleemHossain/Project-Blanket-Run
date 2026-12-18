package com.blanketrun.chat;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondaryPartitionKey;

@DynamoDbBean
public class Conversation {

    private String conversationId;
    private String participantKey; // sorted "<minUserId>#<maxUserId>"
    private String participant1Id;
    private String participant2Id;
    private String createdAt;
    private String updatedAt;

    public Conversation() {
    }

    @DynamoDbPartitionKey
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }

    @DynamoDbSecondaryPartitionKey(indexNames = "GSI_PAIR")
    public String getParticipantKey() { return participantKey; }
    public void setParticipantKey(String participantKey) { this.participantKey = participantKey; }

    public String getParticipant1Id() { return participant1Id; }
    public void setParticipant1Id(String participant1Id) { this.participant1Id = participant1Id; }

    public String getParticipant2Id() { return participant2Id; }
    public void setParticipant2Id(String participant2Id) { this.participant2Id = participant2Id; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
