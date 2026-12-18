package com.blanketrun.notification;

import com.blanketrun.common.DynamoDbTableNames;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;

import java.util.List;

@Repository
public class DynamoDbNotificationRepository implements NotificationRepository {

    private final DynamoDbTable<Notification> notificationTable;

    public DynamoDbNotificationRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbTableNames tables) {
        this.notificationTable = enhancedClient.table(tables.notifications(), TableSchema.fromBean(Notification.class));
    }

    @Override
    public Notification save(Notification notification) {
        notificationTable.putItem(notification);
        return notification;
    }

    @Override
    public List<Notification> findByUserId(String userId) {
        return notificationTable.query(QueryEnhancedRequest.builder()
                        .queryConditional(QueryConditional.keyEqualTo(Key.builder().partitionValue(userId).build()))
                        .scanIndexForward(false)
                        .build())
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }
}
