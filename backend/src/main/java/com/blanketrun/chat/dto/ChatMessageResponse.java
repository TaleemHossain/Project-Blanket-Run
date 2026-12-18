package com.blanketrun.chat.dto;

import com.blanketrun.chat.ChatMessage;

public record ChatMessageResponse(
        String messageId,
        String conversationId,
        String senderId,
        String receiverId,
        String content,
        boolean read,
        String createdAt
) {
    public static ChatMessageResponse from(ChatMessage msg) {
        return new ChatMessageResponse(
                msg.getMessageId(),
                msg.getConversationId(),
                msg.getSenderId(),
                msg.getReceiverId(),
                msg.getContent(),
                Boolean.TRUE.equals(msg.getRead()),
                msg.getCreatedAt()
        );
    }
}
