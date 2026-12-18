package com.blanketrun.user;

import com.blanketrun.common.DuplicateEmailException;
import com.blanketrun.common.DynamoDbTableNames;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbIndex;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Expression;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.TransactPutItemEnhancedRequest;
import software.amazon.awssdk.enhanced.dynamodb.model.TransactWriteItemsEnhancedRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public class DynamoDbUserRepository implements UserRepository {

    private final DynamoDbEnhancedClient enhancedClient;
    private final DynamoDbTable<User> userTable;
    private final DynamoDbTable<EmailRegistry> emailRegistryTable;

    public DynamoDbUserRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbTableNames tables) {
        this.enhancedClient = enhancedClient;
        this.userTable = enhancedClient.table(tables.users(), TableSchema.fromBean(User.class));
        this.emailRegistryTable = enhancedClient.table(tables.emailRegistry(), TableSchema.fromBean(EmailRegistry.class));
    }

    @Override
    public User saveWithUniqueEmail(User user) {
        String normalizedEmail = user.getEmail().trim().toLowerCase(Locale.ROOT);
        user.setEmail(normalizedEmail);

        EmailRegistry registry = new EmailRegistry(normalizedEmail, user.getUserId(), user.getCreatedAt());

        TransactWriteItemsEnhancedRequest request = TransactWriteItemsEnhancedRequest.builder()
                .addPutItem(emailRegistryTable, TransactPutItemEnhancedRequest.builder(EmailRegistry.class)
                        .item(registry)
                        .conditionExpression(Expression.builder().expression("attribute_not_exists(email)").build())
                        .build())
                .addPutItem(userTable, TransactPutItemEnhancedRequest.builder(User.class)
                        .item(user)
                        .conditionExpression(Expression.builder().expression("attribute_not_exists(userId)").build())
                        .build())
                .build();

        try {
            enhancedClient.transactWriteItems(request);
            return user;
        } catch (TransactionCanceledException ex) {
            boolean emailConflict = ex.cancellationReasons() != null && !ex.cancellationReasons().isEmpty()
                    && "ConditionalCheckFailed".equals(ex.cancellationReasons().get(0).code());
            if (emailConflict) {
                throw new DuplicateEmailException(normalizedEmail);
            }
            throw ex;
        }
    }

    @Override
    public User save(User user) {
        if (user.getEmail() != null) {
            user.setEmail(user.getEmail().trim().toLowerCase(Locale.ROOT));
        }
        userTable.putItem(user);
        return user;
    }

    @Override
    public Optional<User> findById(String userId) {
        return Optional.ofNullable(userTable.getItem(Key.builder().partitionValue(userId).build()));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        DynamoDbIndex<User> index = userTable.index("GSI_EMAIL");
        return index.query(QueryConditional.keyEqualTo(Key.builder().partitionValue(normalizedEmail).build()))
                .stream()
                .flatMap(page -> page.items().stream())
                .findFirst();
    }

    @Override
    public List<User> findByGeohash4(String geohash4) {
        DynamoDbIndex<User> index = userTable.index("GSI_GEOHASH");
        return index.query(QueryConditional.keyEqualTo(Key.builder().partitionValue(geohash4).build()))
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }

    @Override
    public List<User> findAllActive() {
        return userTable.scan().items().stream()
                .filter(u -> "ACTIVE".equalsIgnoreCase(u.getAccountStatus()))
                .toList();
    }
}
