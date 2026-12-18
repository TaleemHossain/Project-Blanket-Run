package com.blanketrun.auth;

import com.blanketrun.auth.dto.AuthResponse;
import com.blanketrun.auth.dto.LoginRequest;
import com.blanketrun.auth.dto.RefreshTokenRequest;
import com.blanketrun.auth.dto.RegisterRequest;

public interface AuthProvider {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    AuthResponse refresh(RefreshTokenRequest request);

    void logout(String userId, String refreshToken);
}
