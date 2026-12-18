package com.blanketrun.auth;

import com.blanketrun.auth.dto.AuthResponse;
import com.blanketrun.auth.dto.LoginRequest;
import com.blanketrun.auth.dto.RefreshTokenRequest;
import com.blanketrun.auth.dto.RegisterRequest;
import com.blanketrun.common.ForbiddenException;
import com.blanketrun.common.GeohashUtil;
import com.blanketrun.common.InvalidTokenException;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import com.blanketrun.user.dto.UserProfileResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@ConditionalOnExpression("'${app.auth.mode:local}' != 'cognito'")
public class LocalAuthProvider implements AuthProvider {

    private static final List<String> AVATAR_COLORS = List.of("rose", "sage", "gold");

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final LocalJwtService jwtService;
    private final long refreshExpirationSeconds;
    private final boolean requireOrganizerInvite;
    private final Set<String> organizerInviteCodes;

    public LocalAuthProvider(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            LocalJwtService jwtService,
            @Value("${app.auth.refresh-expiration-seconds:604800}") long refreshExpirationSeconds,
            @Value("${app.auth.require-organizer-invite:false}") boolean requireOrganizerInvite,
            @Value("${app.auth.organizer-invite-codes:}") String inviteCodesRaw
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshExpirationSeconds = refreshExpirationSeconds;
        this.requireOrganizerInvite = requireOrganizerInvite;
        this.organizerInviteCodes = Arrays.stream(inviteCodesRaw.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());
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

        String now = Instant.now().toString();
        String userId = "usr_" + UUID.randomUUID();
        double lat = request.latitude() != null ? request.latitude() : 45.5152;
        double lng = request.longitude() != null ? request.longitude() : -122.6784;

        User user = new User();
        user.setUserId(userId);
        user.setName(request.name().trim());
        user.setInitials(computeInitials(request.name()));
        user.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        user.setPhone(request.phone().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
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
        return issueTokenPair(user, UUID.randomUUID().toString());
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }
        if (!"ACTIVE".equalsIgnoreCase(user.getAccountStatus())) {
            throw new ForbiddenException("Account is not active");
        }

        return issueTokenPair(user, UUID.randomUUID().toString());
    }

    @Override
    public AuthResponse refresh(RefreshTokenRequest request) {
        String tokenHash = jwtService.hashToken(request.refreshToken());
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));

        if (Boolean.TRUE.equals(existing.getUsed()) || Boolean.TRUE.equals(existing.getRevoked())) {
            revokeTokenFamily(existing.getFamilyId());
            throw new InvalidTokenException("Refresh token reuse detected; session revoked");
        }

        if (Instant.parse(existing.getExpiresAt()).isBefore(Instant.now())) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
            throw new InvalidTokenException("Refresh token expired");
        }

        User user = userRepository.findById(existing.getUserId())
                .orElseThrow(() -> new InvalidTokenException("User account no longer exists"));

        AuthResponse rotated = issueTokenPair(user, existing.getFamilyId());
        existing.setUsed(true);
        existing.setRevoked(true);
        existing.setReplacedByHash(jwtService.hashToken(rotated.refreshToken()));
        refreshTokenRepository.save(existing);

        return rotated;
    }

    @Override
    public void logout(String userId, String refreshToken) {
        if (StringUtils.hasText(refreshToken)) {
            String hash = jwtService.hashToken(refreshToken);
            refreshTokenRepository.findByTokenHash(hash).ifPresent(token -> {
                if (token.getUserId().equals(userId)) {
                    revokeTokenFamily(token.getFamilyId());
                }
            });
            return;
        }
        for (RefreshToken token : refreshTokenRepository.findByUserId(userId)) {
            if (!Boolean.TRUE.equals(token.getRevoked())) {
                token.setRevoked(true);
                refreshTokenRepository.save(token);
            }
        }
    }

    private AuthResponse issueTokenPair(User user, String familyId) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = jwtService.generateOpaqueRefreshToken();
        Instant now = Instant.now();
        Instant refreshExpiry = now.plusSeconds(refreshExpirationSeconds);

        RefreshToken tokenEntity = new RefreshToken();
        tokenEntity.setTokenHash(jwtService.hashToken(rawRefreshToken));
        tokenEntity.setUserId(user.getUserId());
        tokenEntity.setFamilyId(familyId);
        tokenEntity.setCreatedAt(now.toString());
        tokenEntity.setExpiresAt(refreshExpiry.toString());
        tokenEntity.setUsed(false);
        tokenEntity.setRevoked(false);
        tokenEntity.setTtlEpoch(refreshExpiry.plusSeconds(86400).getEpochSecond());
        refreshTokenRepository.save(tokenEntity);

        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtService.getAccessExpirationSeconds(),
                UserProfileResponse.from(user)
        );
    }

    private void revokeTokenFamily(String familyId) {
        for (RefreshToken token : refreshTokenRepository.findByFamilyId(familyId)) {
            if (!Boolean.TRUE.equals(token.getRevoked())) {
                token.setRevoked(true);
                refreshTokenRepository.save(token);
            }
        }
    }

    private static String normalizeRole(String rawRole) {
        String upper = rawRole.trim().toUpperCase(Locale.ROOT);
        if ("VOLUNTEER".equals(upper) || "ORGANIZER".equals(upper)) {
            return upper;
        }
        throw new IllegalArgumentException("Role must be VOLUNTEER or ORGANIZER");
    }

    public static String computeInitials(String name) {
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase(Locale.ROOT);
    }
}
