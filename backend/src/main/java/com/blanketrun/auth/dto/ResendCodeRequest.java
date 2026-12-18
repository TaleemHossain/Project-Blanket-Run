package com.blanketrun.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ResendCodeRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Valid email address is required")
        String email
) {
}
