package com.blanketrun.claim;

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
public class DynamoDbClaimRepository implements ClaimRepository {

    private final DynamoDbTable<InventoryClaim> claimTable;

    public DynamoDbClaimRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbTableNames tables) {
        this.claimTable = enhancedClient.table(tables.claims(), TableSchema.fromBean(InventoryClaim.class));
    }

    @Override
    public InventoryClaim save(InventoryClaim claim) {
        claimTable.putItem(claim);
        return claim;
    }

    @Override
    public Optional<InventoryClaim> findById(String claimId) {
        return Optional.ofNullable(claimTable.getItem(Key.builder().partitionValue(claimId).build()));
    }

    @Override
    public List<InventoryClaim> findByOrganizerId(String organizerId) {
        return queryIndex("GSI_ORGANIZER", organizerId);
    }

    @Override
    public List<InventoryClaim> findByVolunteerId(String volunteerId) {
        return queryIndex("GSI_VOLUNTEER", volunteerId);
    }

    @Override
    public List<InventoryClaim> findExpiredByStatus(String status, String cutoffIsoTimestamp) {
        DynamoDbIndex<InventoryClaim> index = claimTable.index("GSI_EXPIRY");
        return index.query(QueryEnhancedRequest.builder()
                        .queryConditional(QueryConditional.sortLessThanOrEqualTo(
                                Key.builder().partitionValue(status).sortValue(cutoffIsoTimestamp).build()))
                        .build())
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }

    private List<InventoryClaim> queryIndex(String indexName, String partitionValue) {
        DynamoDbIndex<InventoryClaim> index = claimTable.index(indexName);
        return index.query(QueryEnhancedRequest.builder()
                        .queryConditional(QueryConditional.keyEqualTo(Key.builder().partitionValue(partitionValue).build()))
                        .scanIndexForward(false)
                        .build())
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }
}
