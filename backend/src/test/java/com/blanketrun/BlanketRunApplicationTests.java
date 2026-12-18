package com.blanketrun;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("local")
class BlanketRunApplicationTests {

    @Test
    void contextLoadsLocallyWithoutAwsCredentials() {
        // Verifies Spring Boot starts cleanly in the local profile
    }
}
