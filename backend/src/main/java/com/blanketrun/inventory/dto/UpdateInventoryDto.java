package com.blanketrun.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateInventoryDto(
        @NotBlank(message = "Title is required")
        String title,

        @Min(value = 0, message = "Quantity cannot be negative")
        Integer amount,

        String unit,
        String note,
        String location,
        Double latitude,
        Double longitude,
        String phone,
        String email,
        String icon,

        @Size(max = 3, message = "At most 3 images are allowed")
        List<String> imageUrls
) {
}
