package com.blanketrun.inventory;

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
public class DynamoDbInventoryRepository implements InventoryRepository {

    private final DynamoDbTable<InventoryItem> inventoryTable;

    public DynamoDbInventoryRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbTableNames tables) {
        this.inventoryTable = enhancedClient.table(tables.inventory(), TableSchema.fromBean(InventoryItem.class));
    }

    @Override
    public InventoryItem save(InventoryItem item) {
        inventoryTable.putItem(item);
        return item;
    }

    @Override
    public Optional<InventoryItem> findById(String inventoryId) {
        return Optional.ofNullable(inventoryTable.getItem(Key.builder().partitionValue(inventoryId).build()));
    }

    @Override
    public List<InventoryItem> findByVolunteerId(String volunteerId) {
        return queryIndex("GSI_VOLUNTEER", volunteerId);
    }

    @Override
    public List<InventoryItem> findByStatus(String status) {
        return queryIndex("GSI_STATUS", status);
    }

    @Override
    public List<InventoryItem> findByGeohash4(String geohash4) {
        return queryIndex("GSI_GEOHASH", geohash4);
    }

    @Override
    public void deleteById(String inventoryId) {
        inventoryTable.deleteItem(Key.builder().partitionValue(inventoryId).build());
    }

    private List<InventoryItem> queryIndex(String indexName, String partitionValue) {
        DynamoDbIndex<InventoryItem> index = inventoryTable.index(indexName);
        return index.query(QueryEnhancedRequest.builder()
                        .queryConditional(QueryConditional.keyEqualTo(Key.builder().partitionValue(partitionValue).build()))
                        .scanIndexForward(false)
                        .build())
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }
}
