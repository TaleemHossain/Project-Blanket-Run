package com.blanketrun.chat;

import com.blanketrun.chat.dto.ChatContactDto;
import com.blanketrun.chat.dto.ChatMessageResponse;
import com.blanketrun.chat.dto.ConversationResponse;
import com.blanketrun.common.ForbiddenException;
import com.blanketrun.common.ResourceNotFoundException;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ChatService {

    private final ChatRepository chatRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatService(
            ChatRepository chatRepository,
            UserRepository userRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.chatRepository = chatRepository;
        this.userRepository = userRepository;
        this.messagingTemplate = messagingTemplate;
    }

    public ConversationResponse startOrGetConversation(String currentUserId, String recipientId) {
        if (currentUserId.equals(recipientId)) {
            throw new IllegalArgumentException("Cannot start a conversation with yourself");
        }
        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
        User recipient = userRepository.findById(recipientId)
                .orElseThrow(() -> new ResourceNotFoundException("Recipient user not found"));

        String pairKey = currentUserId.compareTo(recipientId) < 0
                ? currentUserId + "#" + recipientId
                : recipientId + "#" + currentUserId;

        Optional<Conversation> existing = chatRepository.findConversationByParticipantKey(pairKey);
        if (existing.isPresent()) {
            String convId = existing.get().getConversationId();
            return chatRepository.findUserConversationsOrderByRecent(currentUserId).stream()
                    .filter(uc -> uc.getConversationId().equals(convId))
                    .findFirst()
                    .map(ConversationResponse::from)
                    .orElseGet(() -> createUserConversationEntry(convId, currentUser, recipient, "", existing.get().getCreatedAt(), 0));
        }

        String now = Instant.now().toString();
        String convId = "conv_" + UUID.randomUUID();
        Conversation conv = new Conversation();
        conv.setConversationId(convId);
        conv.setParticipantKey(pairKey);
        conv.setParticipant1Id(currentUserId);
        conv.setParticipant2Id(recipientId);
        conv.setCreatedAt(now);
        conv.setUpdatedAt(now);
        chatRepository.saveConversation(conv);

        createUserConversationEntry(convId, recipient, currentUser, "", now, 0);
        return createUserConversationEntry(convId, currentUser, recipient, "", now, 0);
    }

    public List<ChatContactDto> getContacts(String currentUserId) {
        return userRepository.findAllActive().stream()
                .filter(u -> !u.getUserId().equals(currentUserId))
                .map(ChatContactDto::from)
                .toList();
    }

    public List<ConversationResponse> getInbox(String userId) {
        return chatRepository.findUserConversationsOrderByRecent(userId).stream()
                .map(ConversationResponse::from)
                .toList();
    }

    public List<ChatMessageResponse> getMessages(String conversationId, String currentUserId, int page, int size) {
        Conversation conv = requireMembership(conversationId, currentUserId);
        List<ChatMessage> all = chatRepository.findMessagesByConversationId(conv.getConversationId());
        int fromIndex = Math.min(page * size, all.size());
        int toIndex = Math.min(fromIndex + size, all.size());
        return all.subList(fromIndex, toIndex).stream()
                .map(ChatMessageResponse::from)
                .toList();
    }

    public ChatMessageResponse sendMessage(String conversationId, String authenticatedSenderId, String content) {
        Conversation conv = requireMembership(conversationId, authenticatedSenderId);
        String receiverId = conv.getParticipant1Id().equals(authenticatedSenderId)
                ? conv.getParticipant2Id()
                : conv.getParticipant1Id();

        User sender = userRepository.findById(authenticatedSenderId)
                .orElseThrow(() -> new ResourceNotFoundException("Sender not found"));
        User receiver = userRepository.findById(receiverId)
                .orElseThrow(() -> new ResourceNotFoundException("Recipient not found"));

        Instant now = Instant.now();
        String messageId = String.format("%015d-%s", now.toEpochMilli(), UUID.randomUUID());

        ChatMessage message = new ChatMessage();
        message.setConversationId(conversationId);
        message.setMessageId(messageId);
        message.setSenderId(authenticatedSenderId);
        message.setReceiverId(receiverId);
        message.setContent(content.trim());
        message.setRead(false);
        message.setCreatedAt(now.toString());
        chatRepository.saveMessage(message);

        // Update both users' inbox entries
        int receiverUnread = chatRepository.findUserConversationsOrderByRecent(receiverId).stream()
                .filter(uc -> uc.getConversationId().equals(conversationId))
                .findFirst()
                .map(uc -> uc.getUnreadCount() != null ? uc.getUnreadCount() : 0)
                .orElse(0);

        createUserConversationEntry(conversationId, sender, receiver, message.getContent(), now.toString(), 0);
        createUserConversationEntry(conversationId, receiver, sender, message.getContent(), now.toString(), receiverUnread + 1);

        ChatMessageResponse response = ChatMessageResponse.from(message);
        messagingTemplate.convertAndSendToUser(receiverId, "/queue/messages", response);
        messagingTemplate.convertAndSendToUser(authenticatedSenderId, "/queue/messages", response);

        return response;
    }

    public void markConversationRead(String conversationId, String currentUserId) {
        requireMembership(conversationId, currentUserId);

        List<ChatMessage> messages = chatRepository.findMessagesByConversationId(conversationId);
        for (ChatMessage msg : messages) {
            if (msg.getReceiverId().equals(currentUserId) && !Boolean.TRUE.equals(msg.getRead())) {
                msg.setRead(true);
                chatRepository.saveMessage(msg);
            }
        }

        chatRepository.findUserConversationsOrderByRecent(currentUserId).stream()
                .filter(uc -> uc.getConversationId().equals(conversationId))
                .findFirst()
                .ifPresent(uc -> {
                    uc.setUnreadCount(0);
                    chatRepository.saveUserConversation(uc);
                });
    }

    private Conversation requireMembership(String conversationId, String userId) {
        Conversation conv = chatRepository.findConversationById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        if (!conv.getParticipant1Id().equals(userId) && !conv.getParticipant2Id().equals(userId)) {
            throw new ForbiddenException("You are not a participant of this conversation");
        }
        return conv;
    }

    private ConversationResponse createUserConversationEntry(
            String convId,
            User owner,
            User other,
            String lastMessage,
            String lastMessageAt,
            int unreadCount
    ) {
        UserConversation uc = new UserConversation();
        uc.setUserId(owner.getUserId());
        uc.setConversationId(convId);
        uc.setOtherUserId(other.getUserId());
        uc.setOtherUserName(other.getName());
        uc.setOtherUserInitials(other.getInitials());
        uc.setOtherUserColor(other.getColor() != null ? other.getColor() : "sage");
        uc.setLastMessage(lastMessage);
        uc.setLastMessageAt(lastMessageAt);
        uc.setUnreadCount(unreadCount);
        chatRepository.saveUserConversation(uc);
        return ConversationResponse.from(uc);
    }
}
