package com.blanketrun.delivery;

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
public class DynamoDbDeliveryRepository implements DeliveryRepository {

    private final DynamoDbTable<Delivery> deliveryTable;

    public DynamoDbDeliveryRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbTableNames tables) {
        this.deliveryTable = enhancedClient.table(tables.deliveries(), TableSchema.fromBean(Delivery.class));
    }

    @Override
    public Delivery save(Delivery delivery) {
        deliveryTable.putItem(delivery);
        return delivery;
    }

    @Override
    public Optional<Delivery> findById(String deliveryId) {
        return Optional.ofNullable(deliveryTable.getItem(Key.builder().partitionValue(deliveryId).build()));
    }

    @Override
    public List<Delivery> findByVolunteerId(String volunteerId) {
        DynamoDbIndex<Delivery> index = deliveryTable.index("GSI_VOLUNTEER");
        return index.query(QueryEnhancedRequest.builder()
                        .queryConditional(QueryConditional.keyEqualTo(Key.builder().partitionValue(volunteerId).build()))
                        .scanIndexForward(false)
                        .build())
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }

    @Override
    public List<Delivery> findByOrganizerIdAndStatus(String organizerId, String status) {
        DynamoDbIndex<Delivery> index = deliveryTable.index("GSI_ORGANIZER");
        return index.query(QueryEnhancedRequest.builder()
                        .queryConditional(QueryConditional.sortBeginsWith(
                                Key.builder().partitionValue(organizerId).sortValue(status + "#").build()))
                        .scanIndexForward(false)
                        .build())
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }

    @Override
    public List<Delivery> findExpiredByStatus(String status, String cutoffIsoTimestamp) {
        DynamoDbIndex<Delivery> index = deliveryTable.index("GSI_EXPIRY");
        return index.query(QueryEnhancedRequest.builder()
                        .queryConditional(QueryConditional.sortLessThanOrEqualTo(
                                Key.builder().partitionValue(status).sortValue(cutoffIsoTimestamp).build()))
                        .build())
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }
}
