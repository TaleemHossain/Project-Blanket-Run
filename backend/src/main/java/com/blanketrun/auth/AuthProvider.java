package com.blanketrun.auth;

import com.blanketrun.auth.dto.AuthResponse;
import com.blanketrun.auth.dto.LoginRequest;
import com.blanketrun.auth.dto.RefreshTokenRequest;
import com.blanketrun.auth.dto.RegisterRequest;
import com.blanketrun.auth.dto.ResendCodeRequest;
import com.blanketrun.auth.dto.VerifyEmailRequest;

public interface AuthProvider {

    AuthResponse register(RegisterRequest request);

    default void verifyEmail(VerifyEmailRequest request) {
        throw new UnsupportedOperationException("Email verification is not enabled in this auth mode");
    }

    default void resendCode(ResendCodeRequest request) {
        throw new UnsupportedOperationException("Verification code resend is not enabled in this auth mode");
    }

    AuthResponse login(LoginRequest request);

    AuthResponse refresh(RefreshTokenRequest request);

    void logout(String userId, String refreshToken);
}
