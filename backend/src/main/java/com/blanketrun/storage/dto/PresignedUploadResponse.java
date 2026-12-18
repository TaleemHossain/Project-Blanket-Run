package com.blanketrun.storage.dto;

import java.util.Map;

public record PresignedUploadResponse(
        String objectKey,
        String uploadUrl,
        String method,
        long expiresInSeconds,
        Map<String, String> requiredHeaders
) {
}
