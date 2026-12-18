package com.blanketrun.auth;

import com.blanketrun.auth.dto.AuthResponse;
import com.blanketrun.auth.dto.RegisterRequest;
import com.blanketrun.common.ForbiddenException;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LocalAuthProviderUnitTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private LocalAuthProvider providerWithInviteProtection;

    @BeforeEach
    void setUp() {
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        LocalJwtService jwtService = new LocalJwtService(
                "test-only-32-byte-minimum-secret-key-123456", 3600);
        providerWithInviteProtection = new LocalAuthProvider(
                userRepository,
                refreshTokenRepository,
                encoder,
                jwtService,
                604800,
                true,
                "INVITE-2026,NGO-PARTNER"
        );
    }

    @Test
    void organizerRegistrationWithoutValidInviteCodeIsRejectedWhenEnabled() {
        RegisterRequest request = new RegisterRequest(
                "Test Org", "(555) 111-2222", "org@example.com", "Password123!",
                "Portland", null, null, "ORGANIZER", "BAD-CODE");

        assertThatThrownBy(() -> providerWithInviteProtection.register(request))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("invitation code");
    }

    @Test
    void organizerRegistrationWithValidInviteCodeSucceeds() {
        when(userRepository.saveWithUniqueEmail(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        RegisterRequest request = new RegisterRequest(
                "Harbor House", "(555) 013-2048", "harbor@example.com", "Password123!",
                "18 Maple Street", 45.52, -122.67, "Organizer", "INVITE-2026");

        AuthResponse response = providerWithInviteProtection.register(request);

        assertThat(response.user().role()).isEqualTo("ORGANIZER");
        assertThat(response.accessToken()).isNotBlank();
    }
}
