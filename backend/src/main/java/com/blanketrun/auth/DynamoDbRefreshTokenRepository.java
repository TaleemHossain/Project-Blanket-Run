package com.blanketrun.auth;

import com.blanketrun.common.DynamoDbTableNames;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbIndex;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;

import java.util.List;
import java.util.Optional;

@Repository
public class DynamoDbRefreshTokenRepository implements RefreshTokenRepository {

    private final DynamoDbTable<RefreshToken> tokenTable;

    public DynamoDbRefreshTokenRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbTableNames tables) {
        this.tokenTable = enhancedClient.table(tables.refreshTokens(), TableSchema.fromBean(RefreshToken.class));
    }

    @Override
    public RefreshToken save(RefreshToken token) {
        tokenTable.putItem(token);
        return token;
    }

    @Override
    public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        return Optional.ofNullable(tokenTable.getItem(Key.builder().partitionValue(tokenHash).build()));
    }

    @Override
    public List<RefreshToken> findByUserId(String userId) {
        return queryIndex("GSI_USER", userId);
    }

    @Override
    public List<RefreshToken> findByFamilyId(String familyId) {
        return queryIndex("GSI_FAMILY", familyId);
    }

    private List<RefreshToken> queryIndex(String indexName, String partitionValue) {
        DynamoDbIndex<RefreshToken> index = tokenTable.index(indexName);
        return index.query(QueryConditional.keyEqualTo(Key.builder().partitionValue(partitionValue).build()))
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }
}
