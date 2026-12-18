package com.blanketrun.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Resolves prefixed DynamoDB table names (e.g. {@code local_Users} or {@code prod_Users}).
 */
@Component
public class DynamoDbTableNames {

    private final String prefix;

    public DynamoDbTableNames(@Value("${app.aws.dynamodb.table-prefix:local_}") String prefix) {
        this.prefix = prefix;
    }

    public String users() { return prefix + "Users"; }
    public String emailRegistry() { return prefix + "EmailRegistry"; }
    public String requests() { return prefix + "Requests"; }
    public String deliveries() { return prefix + "Deliveries"; }
    public String inventory() { return prefix + "Inventory"; }
    public String claims() { return prefix + "Claims"; }
    public String conversations() { return prefix + "Conversations"; }
    public String userConversations() { return prefix + "UserConversations"; }
    public String messages() { return prefix + "Messages"; }
    public String notifications() { return prefix + "Notifications"; }
    public String refreshTokens() { return prefix + "RefreshTokens"; }
}
