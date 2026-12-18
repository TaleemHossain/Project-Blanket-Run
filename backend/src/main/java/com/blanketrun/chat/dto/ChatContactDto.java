package com.blanketrun.chat.dto;

import com.blanketrun.user.User;

public record ChatContactDto(
        String userId,
        String name,
        String initials,
        String role,
        String location,
        String color
) {
    public static ChatContactDto from(User u) {
        return new ChatContactDto(
                u.getUserId(),
                u.getName(),
                u.getInitials(),
                u.getRole(),
                u.getLocation(),
                u.getColor()
        );
    }
}
