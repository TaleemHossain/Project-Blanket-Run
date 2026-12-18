package com.blanketrun.chat.dto;

import jakarta.validation.constraints.NotBlank;

public record StartConversationDto(
        @NotBlank(message = "Recipient ID is required")
        String recipientId
) {
}
