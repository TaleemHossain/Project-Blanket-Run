package com.blanketrun.user.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateProfileRequest(
        @NotBlank(message = "Name is required")
        String name,

        @NotBlank(message = "Phone number is required")
        String phone,

        @NotBlank(message = "Location is required")
        String location,

        String profileImageUrl
) {
}
