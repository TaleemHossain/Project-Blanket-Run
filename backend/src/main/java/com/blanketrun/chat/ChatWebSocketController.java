package com.blanketrun.chat;

import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.chat.dto.SendMessageDto;
import jakarta.validation.Valid;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class ChatWebSocketController {

    private final ChatService chatService;

    public ChatWebSocketController(ChatService chatService) {
        this.chatService = chatService;
    }

    @MessageMapping("/chat.send")
    public void handleSendMessage(@Valid @Payload SendMessageDto dto, Principal principal) {
        AuthenticatedUser sender = (AuthenticatedUser) ((Authentication) principal).getPrincipal();
        chatService.sendMessage(dto.conversationId(), sender.userId(), dto.content());
    }
}
