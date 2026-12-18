package com.blanketrun.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApiResponseTest {

    @Test
    void okResponseIncludesDataAndTimestamp() {
        ApiResponse<String> response = ApiResponse.ok("Success", "payload");

        assertThat(response.success()).isTrue();
        assertThat(response.message()).isEqualTo("Success");
        assertThat(response.data()).isEqualTo("payload");
        assertThat(response.timestamp()).isNotNull();
    }

    @Test
    void errorResponseSetsSuccessFalse() {
        ApiResponse<Void> response = ApiResponse.error("Failure");

        assertThat(response.success()).isFalse();
        assertThat(response.message()).isEqualTo("Failure");
        assertThat(response.data()).isNull();
        assertThat(response.timestamp()).isNotNull();
    }
}
