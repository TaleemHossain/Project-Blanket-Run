package com.blanketrun.request;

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
public class DynamoDbRequestRepository implements RequestRepository {

    private final DynamoDbTable<ResourceRequest> requestTable;

    public DynamoDbRequestRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbTableNames tables) {
        this.requestTable = enhancedClient.table(tables.requests(), TableSchema.fromBean(ResourceRequest.class));
    }

    @Override
    public ResourceRequest save(ResourceRequest request) {
        requestTable.putItem(request);
        return request;
    }

    @Override
    public Optional<ResourceRequest> findById(String requestId) {
        return Optional.ofNullable(requestTable.getItem(Key.builder().partitionValue(requestId).build()));
    }

    @Override
    public List<ResourceRequest> findByOrganizerId(String organizerId) {
        return queryIndex("GSI_ORGANIZER", organizerId, false);
    }

    @Override
    public List<ResourceRequest> findByStatus(String status) {
        return queryIndex("GSI_STATUS", status, false);
    }

    @Override
    public List<ResourceRequest> findByGeohash4(String geohash4) {
        return queryIndex("GSI_GEOHASH", geohash4, false);
    }

    private List<ResourceRequest> queryIndex(String indexName, String partitionValue, boolean ascending) {
        DynamoDbIndex<ResourceRequest> index = requestTable.index(indexName);
        QueryEnhancedRequest query = QueryEnhancedRequest.builder()
                .queryConditional(QueryConditional.keyEqualTo(Key.builder().partitionValue(partitionValue).build()))
                .scanIndexForward(ascending)
                .build();
        return index.query(query).stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }
}
