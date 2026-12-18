package com.blanketrun.storage.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PresignedUploadRequest(
        @NotBlank(message = "Resource type is required (requests or inventory)")
        String resourceType,

        @NotBlank(message = "Content type is required")
        String contentType,

        @NotNull(message = "File size in bytes is required")
        @Min(value = 1, message = "File size must be greater than 0")
        @Max(value = 5242880, message = "File size must not exceed 5 MB (5242880 bytes)")
        Long fileSizeBytes
) {
}
