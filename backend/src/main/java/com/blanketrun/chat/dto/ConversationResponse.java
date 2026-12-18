package com.blanketrun.chat.dto;

import com.blanketrun.chat.UserConversation;

public record ConversationResponse(
        String conversationId,
        String otherUserId,
        String otherUserName,
        String otherUserInitials,
        String otherUserColor,
        String lastMessage,
        String lastMessageAt,
        int unreadCount
) {
    public static ConversationResponse from(UserConversation uc) {
        return new ConversationResponse(
                uc.getConversationId(),
                uc.getOtherUserId(),
                uc.getOtherUserName(),
                uc.getOtherUserInitials(),
                uc.getOtherUserColor(),
                uc.getLastMessage(),
                uc.getLastMessageAt(),
                uc.getUnreadCount() != null ? uc.getUnreadCount() : 0
        );
    }
}
