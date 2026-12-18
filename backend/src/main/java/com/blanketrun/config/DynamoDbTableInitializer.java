package com.blanketrun.config;

import com.blanketrun.common.DynamoDbTableNames;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.DescribeTableRequest;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndex;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.Projection;
import software.amazon.awssdk.services.dynamodb.model.ProjectionType;
import software.amazon.awssdk.services.dynamodb.model.ResourceInUseException;
import software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.dynamodb.model.TimeToLiveSpecification;
import software.amazon.awssdk.services.dynamodb.model.UpdateTimeToLiveRequest;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates all 10 DynamoDB tables, GSIs, and TTL settings in DynamoDB Local on startup.
 */
@Component
@Profile("local")
@Order(1)
public class DynamoDbTableInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DynamoDbTableInitializer.class);

    private final DynamoDbClient dynamoDbClient;
    private final DynamoDbTableNames tables;

    public DynamoDbTableInitializer(DynamoDbClient dynamoDbClient, DynamoDbTableNames tables) {
        this.dynamoDbClient = dynamoDbClient;
        this.tables = tables;
    }

    @Override
    public void run(ApplicationArguments args) {
        initializeAllTables();
    }

    public void initializeAllTables() {
        createUsersTable();
        createEmailRegistryTable();
        createRequestsTable();
        createDeliveriesTable();
        createInventoryTable();
        createClaimsTable();
        createConversationsTable();
        createUserConversationsTable();
        createMessagesTable();
        createNotificationsTable();
        createRefreshTokensTable();
    }

    private void createUsersTable() {
        createTableIfAbsent(
                tables.users(),
                List.of(key("userId", KeyType.HASH)),
                List.of(
                        attr("userId", ScalarAttributeType.S),
                        attr("email", ScalarAttributeType.S),
                        attr("geohash4", ScalarAttributeType.S)
                ),
                List.of(
                        gsi("GSI_EMAIL", List.of(key("email", KeyType.HASH))),
                        gsi("GSI_GEOHASH", List.of(key("geohash4", KeyType.HASH), key("userId", KeyType.RANGE)))
                ),
                null
        );
    }

    private void createEmailRegistryTable() {
        createTableIfAbsent(
                tables.emailRegistry(),
                List.of(key("email", KeyType.HASH)),
                List.of(attr("email", ScalarAttributeType.S)),
                List.of(),
                null
        );
    }

    private void createRequestsTable() {
        createTableIfAbsent(
                tables.requests(),
                List.of(key("requestId", KeyType.HASH)),
                List.of(
                        attr("requestId", ScalarAttributeType.S),
                        attr("organizerId", ScalarAttributeType.S),
                        attr("status", ScalarAttributeType.S),
                        attr("geohash4", ScalarAttributeType.S),
                        attr("createdAt", ScalarAttributeType.S)
                ),
                List.of(
                        gsi("GSI_ORGANIZER", List.of(key("organizerId", KeyType.HASH), key("createdAt", KeyType.RANGE))),
                        gsi("GSI_STATUS", List.of(key("status", KeyType.HASH), key("createdAt", KeyType.RANGE))),
                        gsi("GSI_GEOHASH", List.of(key("geohash4", KeyType.HASH), key("createdAt", KeyType.RANGE)))
                ),
                null
        );
    }

    private void createDeliveriesTable() {
        createTableIfAbsent(
                tables.deliveries(),
                List.of(key("deliveryId", KeyType.HASH)),
                List.of(
                        attr("deliveryId", ScalarAttributeType.S),
                        attr("volunteerId", ScalarAttributeType.S),
                        attr("organizerId", ScalarAttributeType.S),
                        attr("status", ScalarAttributeType.S),
                        attr("createdAt", ScalarAttributeType.S),
                        attr("statusCreatedAt", ScalarAttributeType.S),
                        attr("expiresAt", ScalarAttributeType.S)
                ),
                List.of(
                        gsi("GSI_VOLUNTEER", List.of(key("volunteerId", KeyType.HASH), key("createdAt", KeyType.RANGE))),
                        gsi("GSI_ORGANIZER", List.of(key("organizerId", KeyType.HASH), key("statusCreatedAt", KeyType.RANGE))),
                        gsi("GSI_EXPIRY", List.of(key("status", KeyType.HASH), key("expiresAt", KeyType.RANGE)))
                ),
                "ttlEpoch"
        );
    }

    private void createInventoryTable() {
        createTableIfAbsent(
                tables.inventory(),
                List.of(key("inventoryId", KeyType.HASH)),
                List.of(
                        attr("inventoryId", ScalarAttributeType.S),
                        attr("volunteerId", ScalarAttributeType.S),
                        attr("status", ScalarAttributeType.S),
                        attr("geohash4", ScalarAttributeType.S),
                        attr("createdAt", ScalarAttributeType.S)
                ),
                List.of(
                        gsi("GSI_VOLUNTEER", List.of(key("volunteerId", KeyType.HASH), key("createdAt", KeyType.RANGE))),
                        gsi("GSI_STATUS", List.of(key("status", KeyType.HASH), key("createdAt", KeyType.RANGE))),
                        gsi("GSI_GEOHASH", List.of(key("geohash4", KeyType.HASH), key("createdAt", KeyType.RANGE)))
                ),
                null
        );
    }

    private void createClaimsTable() {
        createTableIfAbsent(
                tables.claims(),
                List.of(key("claimId", KeyType.HASH)),
                List.of(
                        attr("claimId", ScalarAttributeType.S),
                        attr("organizerId", ScalarAttributeType.S),
                        attr("volunteerId", ScalarAttributeType.S),
                        attr("status", ScalarAttributeType.S),
                        attr("createdAt", ScalarAttributeType.S),
                        attr("expiresAt", ScalarAttributeType.S)
                ),
                List.of(
                        gsi("GSI_ORGANIZER", List.of(key("organizerId", KeyType.HASH), key("createdAt", KeyType.RANGE))),
                        gsi("GSI_VOLUNTEER", List.of(key("volunteerId", KeyType.HASH), key("createdAt", KeyType.RANGE))),
                        gsi("GSI_EXPIRY", List.of(key("status", KeyType.HASH), key("expiresAt", KeyType.RANGE)))
                ),
                "ttlEpoch"
        );
    }

    private void createConversationsTable() {
        createTableIfAbsent(
                tables.conversations(),
                List.of(key("conversationId", KeyType.HASH)),
                List.of(
                        attr("conversationId", ScalarAttributeType.S),
                        attr("participantKey", ScalarAttributeType.S)
                ),
                List.of(
                        gsi("GSI_PAIR", List.of(key("participantKey", KeyType.HASH)))
                ),
                null
        );
    }

    private void createUserConversationsTable() {
        createTableIfAbsent(
                tables.userConversations(),
                List.of(key("userId", KeyType.HASH), key("conversationId", KeyType.RANGE)),
                List.of(
                        attr("userId", ScalarAttributeType.S),
                        attr("conversationId", ScalarAttributeType.S),
                        attr("lastMessageAt", ScalarAttributeType.S)
                ),
                List.of(
                        gsi("GSI_RECENT", List.of(key("userId", KeyType.HASH), key("lastMessageAt", KeyType.RANGE)))
                ),
                null
        );
    }

    private void createMessagesTable() {
        createTableIfAbsent(
                tables.messages(),
                List.of(key("conversationId", KeyType.HASH), key("messageId", KeyType.RANGE)),
                List.of(
                        attr("conversationId", ScalarAttributeType.S),
                        attr("messageId", ScalarAttributeType.S)
                ),
                List.of(),
                null
        );
    }

    private void createNotificationsTable() {
        createTableIfAbsent(
                tables.notifications(),
                List.of(key("userId", KeyType.HASH), key("notificationId", KeyType.RANGE)),
                List.of(
                        attr("userId", ScalarAttributeType.S),
                        attr("notificationId", ScalarAttributeType.S)
                ),
                List.of(),
                "ttlEpoch"
        );
    }

    private void createRefreshTokensTable() {
        createTableIfAbsent(
                tables.refreshTokens(),
                List.of(key("tokenHash", KeyType.HASH)),
                List.of(
                        attr("tokenHash", ScalarAttributeType.S),
                        attr("userId", ScalarAttributeType.S),
                        attr("familyId", ScalarAttributeType.S)
                ),
                List.of(
                        gsi("GSI_USER", List.of(key("userId", KeyType.HASH))),
                        gsi("GSI_FAMILY", List.of(key("familyId", KeyType.HASH)))
                ),
                "ttlEpoch"
        );
    }

    private void createTableIfAbsent(
            String tableName,
            List<KeySchemaElement> keySchema,
            List<AttributeDefinition> attributes,
            List<GlobalSecondaryIndex> gsis,
            String ttlAttribute
    ) {
        if (tableExists(tableName)) {
            log.debug("DynamoDB table '{}' already exists", tableName);
            return;
        }

        CreateTableRequest.Builder builder = CreateTableRequest.builder()
                .tableName(tableName)
                .keySchema(keySchema)
                .attributeDefinitions(attributes)
                .billingMode(BillingMode.PAY_PER_REQUEST);

        if (!gsis.isEmpty()) {
            builder.globalSecondaryIndexes(gsis);
        }

        try {
            dynamoDbClient.createTable(builder.build());
            dynamoDbClient.waiter().waitUntilTableExists(
                    DescribeTableRequest.builder().tableName(tableName).build());
            log.info("Created DynamoDB table '{}' with {} GSI(s)", tableName, gsis.size());

            if (ttlAttribute != null) {
                dynamoDbClient.updateTimeToLive(UpdateTimeToLiveRequest.builder()
                        .tableName(tableName)
                        .timeToLiveSpecification(TimeToLiveSpecification.builder()
                                .attributeName(ttlAttribute)
                                .enabled(true)
                                .build())
                        .build());
            }
        } catch (ResourceInUseException ignored) {
            log.debug("DynamoDB table '{}' was created concurrently", tableName);
        }
    }

    private boolean tableExists(String tableName) {
        try {
            dynamoDbClient.describeTable(DescribeTableRequest.builder().tableName(tableName).build());
            return true;
        } catch (ResourceNotFoundException e) {
            return false;
        }
    }

    private static KeySchemaElement key(String name, KeyType type) {
        return KeySchemaElement.builder().attributeName(name).keyType(type).build();
    }

    private static AttributeDefinition attr(String name, ScalarAttributeType type) {
        return AttributeDefinition.builder().attributeName(name).attributeType(type).build();
    }

    private static GlobalSecondaryIndex gsi(String indexName, List<KeySchemaElement> keys) {
        return GlobalSecondaryIndex.builder()
                .indexName(indexName)
                .keySchema(new ArrayList<>(keys))
                .projection(Projection.builder().projectionType(ProjectionType.ALL).build())
                .build();
    }
}
