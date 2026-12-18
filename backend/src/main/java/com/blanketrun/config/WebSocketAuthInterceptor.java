package com.blanketrun.config;

import com.blanketrun.auth.AccessTokenValidator;
import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.common.InvalidTokenException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Enforces JWT authentication on STOMP CONNECT and requires an authenticated Principal on SUBSCRIBE/SEND.
 */
@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private final ObjectProvider<AccessTokenValidator> tokenValidatorProvider;

    public WebSocketAuthInterceptor(ObjectProvider<AccessTokenValidator> tokenValidatorProvider) {
        this.tokenValidatorProvider = tokenValidatorProvider;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String authHeader = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
            if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
                throw new MessagingException("Missing Bearer token on WebSocket CONNECT");
            }
            String token = authHeader.substring(7).trim();
            AccessTokenValidator tokenValidator = tokenValidatorProvider.getIfAvailable();
            if (tokenValidator == null) {
                throw new MessagingException("JWT validation service unavailable");
            }
            try {
                AuthenticatedUser user = tokenValidator.parseAndValidate(token);
                var auth = new UsernamePasswordAuthenticationToken(
                        user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
                accessor.setUser(auth);
            } catch (InvalidTokenException ex) {
                throw new MessagingException("Invalid or expired WebSocket JWT");
            }
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())
                || StompCommand.SEND.equals(accessor.getCommand())) {
            if (accessor.getUser() == null) {
                throw new MessagingException("Unauthenticated WebSocket frame rejected");
            }
        }

        return message;
    }
}
