package com.blanketrun.user.dto;

import com.blanketrun.user.User;

public record UserProfileResponse(
        String userId,
        String name,
        String initials,
        String email,
        String phone,
        String role,
        String accountStatus,
        String location,
        Double latitude,
        Double longitude,
        String profileImageUrl,
        String color
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getUserId(),
                user.getName(),
                user.getInitials(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getAccountStatus(),
                user.getLocation(),
                user.getLatitude(),
                user.getLongitude(),
                user.getProfileImageUrl(),
                user.getColor()
        );
    }
}
