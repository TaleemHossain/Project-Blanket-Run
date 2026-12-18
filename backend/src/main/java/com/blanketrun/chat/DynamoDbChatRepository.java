package com.blanketrun.chat;

import com.blanketrun.common.DynamoDbTableNames;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbIndex;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;

import java.util.List;
import java.util.Optional;

@Repository
public class DynamoDbChatRepository implements ChatRepository {

    private final DynamoDbTable<Conversation> conversationTable;
    private final DynamoDbTable<UserConversation> userConversationTable;
    private final DynamoDbTable<ChatMessage> messageTable;

    public DynamoDbChatRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbTableNames tables) {
        this.conversationTable = enhancedClient.table(tables.conversations(), TableSchema.fromBean(Conversation.class));
        this.userConversationTable = enhancedClient.table(tables.userConversations(), TableSchema.fromBean(UserConversation.class));
        this.messageTable = enhancedClient.table(tables.messages(), TableSchema.fromBean(ChatMessage.class));
    }

    @Override
    public Conversation saveConversation(Conversation conversation) {
        conversationTable.putItem(conversation);
        return conversation;
    }

    @Override
    public Optional<Conversation> findConversationById(String conversationId) {
        return Optional.ofNullable(conversationTable.getItem(Key.builder().partitionValue(conversationId).build()));
    }

    @Override
    public Optional<Conversation> findConversationByParticipantKey(String participantKey) {
        DynamoDbIndex<Conversation> index = conversationTable.index("GSI_PAIR");
        return index.query(QueryConditional.keyEqualTo(Key.builder().partitionValue(participantKey).build()))
                .stream()
                .flatMap(page -> page.items().stream())
                .findFirst();
    }

    @Override
    public UserConversation saveUserConversation(UserConversation userConversation) {
        userConversationTable.putItem(userConversation);
        return userConversation;
    }

    @Override
    public List<UserConversation> findUserConversationsOrderByRecent(String userId) {
        DynamoDbIndex<UserConversation> index = userConversationTable.index("GSI_RECENT");
        return index.query(QueryEnhancedRequest.builder()
                        .queryConditional(QueryConditional.keyEqualTo(Key.builder().partitionValue(userId).build()))
                        .scanIndexForward(false)
                        .build())
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }

    @Override
    public ChatMessage saveMessage(ChatMessage message) {
        messageTable.putItem(message);
        return message;
    }

    @Override
    public List<ChatMessage> findMessagesByConversationId(String conversationId) {
        return messageTable.query(QueryEnhancedRequest.builder()
                        .queryConditional(QueryConditional.keyEqualTo(Key.builder().partitionValue(conversationId).build()))
                        .scanIndexForward(true)
                        .build())
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }
}
