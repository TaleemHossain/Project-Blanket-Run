package com.blanketrun.auth;

import com.blanketrun.auth.dto.AuthResponse;
import com.blanketrun.auth.dto.LoginRequest;
import com.blanketrun.auth.dto.RefreshTokenRequest;
import com.blanketrun.auth.dto.RegisterRequest;
import com.blanketrun.auth.dto.ResendCodeRequest;
import com.blanketrun.auth.dto.VerifyEmailRequest;
import com.blanketrun.common.ForbiddenException;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminAddUserToGroupRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminConfirmSignUpRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthenticationResultType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.CodeMismatchException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ConfirmSignUpRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InitiateAuthRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InitiateAuthResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ResendConfirmationCodeRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.RevokeTokenRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotConfirmedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CognitoAuthProviderUnitTest {

    private CognitoIdentityProviderClient cognitoClient;
    private UserRepository userRepository;
    private CognitoJwtValidator jwtValidator;
    private CognitoAuthProvider provider;

    @BeforeEach
    void setUp() {
        cognitoClient = mock(CognitoIdentityProviderClient.class);
        userRepository = mock(UserRepository.class);
        jwtValidator = mock(CognitoJwtValidator.class);
        provider = new CognitoAuthProvider(
                cognitoClient,
                userRepository,
                jwtValidator,
                "ap-southeast-2_testPool",
                "test-client-id",
                false,
                ""
        );
    }

    @Test
    void registerOnlyCallsSignUpAndDoesNotConfirmOrSaveProfile() {
        when(userRepository.findByEmail("alex@example.com")).thenReturn(Optional.empty());
        when(cognitoClient.signUp(any(SignUpRequest.class)))
                .thenReturn(SignUpResponse.builder().userSub("cognito-sub-123").build());

        AuthResponse response = provider.register(new RegisterRequest(
                "Alex Morgan",
                "0412345678",
                "alex@example.com",
                "Password123!",
                "Sydney",
                -33.8688,
                151.2093,
                "Organizer",
                null
        ));

        verify(cognitoClient).signUp(any(SignUpRequest.class));
        verify(cognitoClient, never()).adminConfirmSignUp(any(AdminConfirmSignUpRequest.class));
        verify(cognitoClient, never()).adminAddUserToGroup(any(AdminAddUserToGroupRequest.class));
        verify(userRepository, never()).saveWithUniqueEmail(any(User.class));

        assertThat(response.verificationRequired()).isTrue();
        assertThat(response.accessToken()).isNull();
        assertThat(response.user().email()).isEqualTo("alex@example.com");
    }

    @Test
    void verifyEmailConfirmsUserAssignsGroupAndSavesDynamoProfile() {
        when(userRepository.findByEmail("alex@example.com")).thenReturn(Optional.empty());
        when(cognitoClient.adminGetUser(any(AdminGetUserRequest.class)))
                .thenReturn(AdminGetUserResponse.builder()
                        .userAttributes(AttributeType.builder().name("sub").value("cognito-sub-123").build())
                        .build());

        provider.verifyEmail(new VerifyEmailRequest(
                "alex@example.com",
                "123456",
                "Alex Morgan",
                "0412345678",
                "Sydney",
                -33.8688,
                151.2093,
                "Organizer"
        ));

        verify(cognitoClient).confirmSignUp(any(ConfirmSignUpRequest.class));
        ArgumentCaptor<AdminAddUserToGroupRequest> groupCaptor = ArgumentCaptor.forClass(AdminAddUserToGroupRequest.class);
        verify(cognitoClient).adminAddUserToGroup(groupCaptor.capture());
        assertThat(groupCaptor.getValue().groupName()).isEqualTo("ORGANIZER");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveWithUniqueEmail(userCaptor.capture());
        assertThat(userCaptor.getValue().getUserId()).isEqualTo("cognito-sub-123");
        assertThat(userCaptor.getValue().getAccountStatus()).isEqualTo("ACTIVE");
    }

    @Test
    void verifyEmailRejectsInvalidCodeWithoutSavingUser() {
        when(userRepository.findByEmail("alex@example.com")).thenReturn(Optional.empty());
        when(cognitoClient.confirmSignUp(any(ConfirmSignUpRequest.class)))
                .thenThrow(CodeMismatchException.builder().message("Invalid code").build());

        assertThatThrownBy(() -> provider.verifyEmail(new VerifyEmailRequest(
                "alex@example.com",
                "000000",
                "Alex Morgan",
                "0412345678",
                "Sydney",
                -33.8688,
                151.2093,
                "Volunteer"
        )))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid verification code");

        verify(userRepository, never()).saveWithUniqueEmail(any(User.class));
    }

    @Test
    void resendCodeAndLoginUnconfirmedAndRefreshLogoutWork() {
        when(userRepository.findByEmail("unverified@example.com")).thenReturn(Optional.empty());
        provider.resendCode(new ResendCodeRequest("unverified@example.com"));
        verify(cognitoClient).resendConfirmationCode(any(ResendConfirmationCodeRequest.class));

        when(cognitoClient.initiateAuth(any(InitiateAuthRequest.class)))
                .thenThrow(UserNotConfirmedException.builder().message("User is not confirmed").build());
        assertThatThrownBy(() -> provider.login(new LoginRequest("unverified@example.com", "Password123!")))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("verify your email");

        User user = new User();
        user.setUserId("cognito-sub-123");
        user.setName("Alex Morgan");
        user.setInitials("AM");
        user.setEmail("alex@example.com");
        user.setPhone("0412345678");
        user.setRole("VOLUNTEER");
        user.setAccountStatus("ACTIVE");
        user.setLocation("Sydney");

        when(cognitoClient.initiateAuth(any(InitiateAuthRequest.class)))
                .thenReturn(InitiateAuthResponse.builder()
                        .authenticationResult(AuthenticationResultType.builder()
                                .accessToken("access-1")
                                .refreshToken("refresh-1")
                                .expiresIn(3600)
                                .build())
                        .build());
        when(userRepository.findById("cognito-sub-123")).thenReturn(Optional.of(user));
        when(jwtValidator.parseAndValidate("access-1"))
                .thenReturn(new AuthenticatedUser("cognito-sub-123", "alex@example.com", "VOLUNTEER"));

        AuthResponse refreshRes = provider.refresh(new RefreshTokenRequest("refresh-1"));
        assertThat(refreshRes.accessToken()).isEqualTo("access-1");

        provider.logout("cognito-sub-123", "refresh-1");
        verify(cognitoClient).revokeToken(any(RevokeTokenRequest.class));
    }
}
