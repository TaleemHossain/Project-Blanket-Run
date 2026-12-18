package com.blanketrun.auth;

import com.blanketrun.auth.dto.AuthResponse;
import com.blanketrun.auth.dto.LoginRequest;
import com.blanketrun.auth.dto.RefreshTokenRequest;
import com.blanketrun.auth.dto.RegisterRequest;
import com.blanketrun.auth.dto.ResendCodeRequest;
import com.blanketrun.auth.dto.VerifyEmailRequest;
import com.blanketrun.common.ConflictException;
import com.blanketrun.common.DuplicateEmailException;
import com.blanketrun.common.ForbiddenException;
import com.blanketrun.common.GeohashUtil;
import com.blanketrun.common.InvalidTokenException;
import com.blanketrun.common.TooManyAttemptsException;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import com.blanketrun.user.dto.UserProfileResponse;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminAddUserToGroupRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthFlowType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthenticationResultType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.CodeMismatchException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.CognitoIdentityProviderException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ConfirmSignUpRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ExpiredCodeException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InitiateAuthRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InitiateAuthResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InvalidParameterException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InvalidPasswordException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.LimitExceededException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ResendConfirmationCodeRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.RevokeTokenRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.TooManyFailedAttemptsException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotConfirmedException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotFoundException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserStatusType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UsernameExistsException;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@ConditionalOnProperty(name = "app.auth.mode", havingValue = "cognito")
public class CognitoAuthProvider implements AuthProvider {

    private static final List<String> AVATAR_COLORS = List.of("rose", "sage", "gold");

    private final CognitoIdentityProviderClient cognitoClient;
    private final UserRepository userRepository;
    private final CognitoJwtValidator jwtValidator;
    private final String userPoolId;
    private final String appClientId;
    private final boolean requireOrganizerInvite;
    private final Set<String> organizerInviteCodes;

    @Autowired
    public CognitoAuthProvider(
            UserRepository userRepository,
            CognitoJwtValidator jwtValidator,
            @Value("${app.aws.region:ap-southeast-2}") String region,
            @Value("${app.aws.cognito.user-pool-id}") String userPoolId,
            @Value("${app.aws.cognito.app-client-id}") String appClientId,
            @Value("${app.auth.require-organizer-invite:false}") boolean requireOrganizerInvite,
            @Value("${app.auth.organizer-invite-codes:}") String inviteCodesRaw
    ) {
        this(
                CognitoIdentityProviderClient.builder()
                        .region(Region.of(region))
                        .credentialsProvider(DefaultCredentialsProvider.create())
                        .build(),
                userRepository,
                jwtValidator,
                userPoolId,
                appClientId,
                requireOrganizerInvite,
                inviteCodesRaw
        );
    }

    CognitoAuthProvider(
            CognitoIdentityProviderClient cognitoClient,
            UserRepository userRepository,
            CognitoJwtValidator jwtValidator,
            String userPoolId,
            String appClientId,
            boolean requireOrganizerInvite,
            String inviteCodesRaw
    ) {
        this.cognitoClient = cognitoClient;
        this.userRepository = userRepository;
        this.jwtValidator = jwtValidator;
        this.userPoolId = userPoolId;
        this.appClientId = appClientId;
        this.requireOrganizerInvite = requireOrganizerInvite;
        this.organizerInviteCodes = Arrays.stream((inviteCodesRaw == null ? "" : inviteCodesRaw).split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());
    }

    @PreDestroy
    public void close() {
        cognitoClient.close();
    }

    @Override
    public AuthResponse register(RegisterRequest request) {
        String normalizedRole = normalizeRole(request.role());
        if ("ORGANIZER".equals(normalizedRole) && requireOrganizerInvite) {
            if (!StringUtils.hasText(request.inviteCode())
                    || !organizerInviteCodes.contains(request.inviteCode().trim())) {
                throw new ForbiddenException("Valid organizer invitation code is required");
            }
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.findByEmail(email).isPresent()) {
            throw new DuplicateEmailException("Email is already registered");
        }

        try {
            cognitoClient.signUp(SignUpRequest.builder()
                    .clientId(appClientId)
                    .username(email)
                    .password(request.password())
                    .userAttributes(
                            AttributeType.builder().name("email").value(email).build(),
                            AttributeType.builder().name("name").value(request.name().trim()).build()
                    )
                    .build());
        } catch (UsernameExistsException ex) {
            AdminGetUserResponse existing = cognitoClient.adminGetUser(AdminGetUserRequest.builder()
                    .userPoolId(userPoolId)
                    .username(email)
                    .build());
            if (existing.userStatus() == UserStatusType.UNCONFIRMED) {
                resendCode(new ResendCodeRequest(email));
                return AuthResponse.pendingVerification(email, normalizedRole);
            }
            throw new DuplicateEmailException("Email is already registered");
        } catch (InvalidPasswordException | InvalidParameterException ex) {
            String msg = ex.awsErrorDetails() != null ? ex.awsErrorDetails().errorMessage() : ex.getMessage();
            throw new IllegalArgumentException(msg);
        }

        return AuthResponse.pendingVerification(email, normalizedRole);
    }

    @Override
    public void verifyEmail(VerifyEmailRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String code = request.code().trim();
        String normalizedRole = normalizeRole(request.role());

        if (userRepository.findByEmail(email).isPresent()) {
            throw new ConflictException("Account is already verified. Please sign in.");
        }

        try {
            cognitoClient.confirmSignUp(ConfirmSignUpRequest.builder()
                    .clientId(appClientId)
                    .username(email)
                    .confirmationCode(code)
                    .build());
        } catch (CodeMismatchException ex) {
            throw new IllegalArgumentException("Invalid verification code");
        } catch (ExpiredCodeException ex) {
            throw new IllegalArgumentException("Verification code has expired. Please request a new code.");
        } catch (TooManyFailedAttemptsException | LimitExceededException ex) {
            throw new TooManyAttemptsException("Too many verification attempts. Please try again later.");
        } catch (NotAuthorizedException | UserNotFoundException | InvalidParameterException ex) {
            throw new IllegalArgumentException("Unable to verify this account. Please check your email or sign up again.");
        }

        AdminGetUserResponse cognitoUser = cognitoClient.adminGetUser(AdminGetUserRequest.builder()
                .userPoolId(userPoolId)
                .username(email)
                .build());

        String userId = cognitoUser.userAttributes().stream()
                .filter(attr -> "sub".equals(attr.name()))
                .map(AttributeType::value)
                .findFirst()
                .filter(StringUtils::hasText)
                .orElseThrow(() -> new IllegalStateException("Cognito user sub missing after confirmation"));

        cognitoClient.adminAddUserToGroup(AdminAddUserToGroupRequest.builder()
                .userPoolId(userPoolId)
                .username(email)
                .groupName(normalizedRole)
                .build());

        String now = Instant.now().toString();
        double lat = request.latitude() != null ? request.latitude() : -33.8688;
        double lng = request.longitude() != null ? request.longitude() : 151.2093;

        User user = new User();
        user.setUserId(userId);
        user.setName(request.name().trim());
        user.setInitials(computeInitials(request.name()));
        user.setEmail(email);
        user.setPhone(request.phone().trim());
        user.setPasswordHash("COGNITO_MANAGED");
        user.setRole(normalizedRole);
        user.setAccountStatus("ACTIVE");
        user.setLocation(request.location().trim());
        user.setLatitude(lat);
        user.setLongitude(lng);
        user.setGeohash4(GeohashUtil.encode(lat, lng, 4));
        user.setColor(AVATAR_COLORS.get(Math.abs(userId.hashCode()) % AVATAR_COLORS.size()));
        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        userRepository.saveWithUniqueEmail(user);
    }

    @Override
    public void resendCode(ResendCodeRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.findByEmail(email).isPresent()) {
            throw new ConflictException("Account is already verified. Please sign in.");
        }
        try {
            cognitoClient.resendConfirmationCode(ResendConfirmationCodeRequest.builder()
                    .clientId(appClientId)
                    .username(email)
                    .build());
        } catch (LimitExceededException ex) {
            throw new TooManyAttemptsException("Too many resend attempts. Please wait before trying again.");
        } catch (UserNotFoundException | InvalidParameterException ex) {
            throw new IllegalArgumentException("Unable to resend verification code for this email.");
        }
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        AuthenticationResultType tokens = initiatePasswordAuth(email, request.password());
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("User profile not found"));
        return new AuthResponse(
                tokens.accessToken(),
                tokens.refreshToken(),
                "Bearer",
                tokens.expiresIn() != null ? tokens.expiresIn() : 3600L,
                UserProfileResponse.from(user)
        );
    }

    @Override
    public AuthResponse refresh(RefreshTokenRequest request) {
        if (!StringUtils.hasText(request.refreshToken())) {
            throw new InvalidTokenException("Refresh token is required");
        }
        try {
            InitiateAuthResponse response = cognitoClient.initiateAuth(InitiateAuthRequest.builder()
                    .authFlow(AuthFlowType.REFRESH_TOKEN_AUTH)
                    .clientId(appClientId)
                    .authParameters(Map.of("REFRESH_TOKEN", request.refreshToken().trim()))
                    .build());
            AuthenticationResultType result = response.authenticationResult();
            AuthenticatedUser principal = jwtValidator.parseAndValidate(result.accessToken());
            User user = userRepository.findById(principal.userId())
                    .orElseThrow(() -> new InvalidTokenException("User profile not found"));
            String refreshToken = StringUtils.hasText(result.refreshToken())
                    ? result.refreshToken()
                    : request.refreshToken().trim();
            return new AuthResponse(
                    result.accessToken(),
                    refreshToken,
                    "Bearer",
                    result.expiresIn() != null ? result.expiresIn() : 3600L,
                    UserProfileResponse.from(user)
            );
        } catch (NotAuthorizedException ex) {
            throw new InvalidTokenException("Invalid or expired refresh token");
        }
    }

    @Override
    public void logout(String userId, String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            return;
        }
        try {
            cognitoClient.revokeToken(RevokeTokenRequest.builder()
                    .clientId(appClientId)
                    .token(refreshToken.trim())
                    .build());
        } catch (CognitoIdentityProviderException ignored) {
            // Token may already be expired or revoked
        }
    }

    private AuthenticationResultType initiatePasswordAuth(String email, String password) {
        try {
            InitiateAuthResponse response = cognitoClient.initiateAuth(InitiateAuthRequest.builder()
                    .authFlow(AuthFlowType.USER_PASSWORD_AUTH)
                    .clientId(appClientId)
                    .authParameters(Map.of(
                            "USERNAME", email,
                            "PASSWORD", password
                    ))
                    .build());
            return response.authenticationResult();
        } catch (UserNotConfirmedException ex) {
            throw new ForbiddenException("Please verify your email before signing in.");
        } catch (NotAuthorizedException | UserNotFoundException ex) {
            throw new BadCredentialsException("Invalid email or password");
        }
    }

    private String normalizeRole(String role) {
        if (!StringUtils.hasText(role)) {
            throw new IllegalArgumentException("Role is required");
        }
        String upper = role.trim().toUpperCase(Locale.ROOT);
        if (!"VOLUNTEER".equals(upper) && !"ORGANIZER".equals(upper)) {
            throw new IllegalArgumentException("Role must be VOLUNTEER or ORGANIZER");
        }
        return upper;
    }

    private String computeInitials(String name) {
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }
}
