package com.blanketrun.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyCodeDto(
        @NotBlank(message = "Confirmation code is required")
        @Pattern(regexp = "\\d{6}", message = "Confirmation code must be 6 digits")
        String code
) {
}
