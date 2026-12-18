package com.blanketrun;

import com.blanketrun.auth.AuthProvider;
import com.blanketrun.auth.CognitoAuthProvider;
import com.blanketrun.common.DynamoDbTableNames;
import com.blanketrun.storage.S3StorageService;
import com.blanketrun.storage.StorageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("aws")
@TestPropertySource(properties = {
        "COGNITO_USER_POOL_ID=ap-southeast-2_testPool",
        "COGNITO_APP_CLIENT_ID=test-app-client-id",
        "AWS_S3_BUCKET=test-blanket-run-bucket"
})
class AwsProfileConfigurationTest {

    @Autowired
    private DynamoDbTableNames tableNames;

    @Autowired
    private AuthProvider authProvider;

    @Autowired
    private StorageService storageService;

    @Autowired
    private DynamoDbClient dynamoDbClient;

    @Test
    void awsProfileUsesProdPrefixApSoutheast2CognitoAndS3() {
        assertThat(tableNames.users()).isEqualTo("prod_Users");
        assertThat(tableNames.refreshTokens()).isEqualTo("prod_RefreshTokens");
        assertThat(authProvider).isInstanceOf(CognitoAuthProvider.class);
        assertThat(storageService).isInstanceOf(S3StorageService.class);
        assertThat(dynamoDbClient.serviceClientConfiguration().region()).isEqualTo(Region.AP_SOUTHEAST_2);
    }
}
