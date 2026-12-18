package com.blanketrun.chat;

import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.chat.dto.ChatContactDto;
import com.blanketrun.chat.dto.ChatMessageResponse;
import com.blanketrun.chat.dto.ConversationResponse;
import com.blanketrun.chat.dto.SendMessageDto;
import com.blanketrun.chat.dto.StartConversationDto;
import com.blanketrun.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/contacts")
    public ResponseEntity<ApiResponse<List<ChatContactDto>>> getContacts(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Chat contacts retrieved",
                chatService.getContacts(currentUser.userId())));
    }

    @PostMapping("/conversations")
    public ResponseEntity<ApiResponse<ConversationResponse>> startOrGetConversation(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody StartConversationDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Conversation ready",
                        chatService.startOrGetConversation(currentUser.userId(), dto.recipientId())));
    }

    @GetMapping("/conversations")
    public ResponseEntity<ApiResponse<List<ConversationResponse>>> getInbox(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Conversations retrieved",
                chatService.getInbox(currentUser.userId())));
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<ApiResponse<List<ChatMessageResponse>>> getMessages(
            @PathVariable String conversationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Messages retrieved",
                chatService.getMessages(conversationId, currentUser.userId(), page, size)));
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<ApiResponse<ChatMessageResponse>> sendMessageRest(
            @PathVariable String conversationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody SendMessageDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Message sent",
                        chatService.sendMessage(conversationId, currentUser.userId(), dto.content())));
    }

    @PostMapping("/conversations/{conversationId}/read")
    public ResponseEntity<ApiResponse<Void>> markRead(
            @PathVariable String conversationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        chatService.markConversationRead(conversationId, currentUser.userId());
        return ResponseEntity.ok(ApiResponse.ok("Conversation marked as read"));
    }
}
