package com.blanketrun.auth.dto;

import com.blanketrun.user.dto.UserProfileResponse;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        UserProfileResponse user,
        boolean verificationRequired
) {
    public AuthResponse(
            String accessToken,
            String refreshToken,
            String tokenType,
            long expiresIn,
            UserProfileResponse user
    ) {
        this(accessToken, refreshToken, tokenType, expiresIn, user, false);
    }

    public static AuthResponse pendingVerification(String email, String role) {
        UserProfileResponse pendingUser = new UserProfileResponse(
                null, null, null, email, null, role, "PENDING_VERIFICATION", null, null, null, null, null);
        return new AuthResponse(null, null, "Bearer", 0L, pendingUser, true);
    }
}
