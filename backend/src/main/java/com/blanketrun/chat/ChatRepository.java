package com.blanketrun.chat;

import java.util.List;
import java.util.Optional;

public interface ChatRepository {

    Conversation saveConversation(Conversation conversation);

    Optional<Conversation> findConversationById(String conversationId);

    Optional<Conversation> findConversationByParticipantKey(String participantKey);

    UserConversation saveUserConversation(UserConversation userConversation);

    List<UserConversation> findUserConversationsOrderByRecent(String userId);

    ChatMessage saveMessage(ChatMessage message);

    List<ChatMessage> findMessagesByConversationId(String conversationId);
}
