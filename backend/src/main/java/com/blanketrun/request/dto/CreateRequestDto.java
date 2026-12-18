package com.blanketrun.request.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateRequestDto(
        @NotBlank(message = "Title is required")
        String title,

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        Integer original,

        String note,
        String address,
        Double latitude,
        Double longitude,
        String phone,
        String contactEmail,

        @Size(max = 3, message = "At most 3 images are allowed")
        List<String> imageUrls
) {
}
