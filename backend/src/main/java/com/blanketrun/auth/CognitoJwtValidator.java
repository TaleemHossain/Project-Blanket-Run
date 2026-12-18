package com.blanketrun.auth;

import com.blanketrun.common.InvalidTokenException;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

@Service
@ConditionalOnProperty(name = "app.auth.mode", havingValue = "cognito")
public class CognitoJwtValidator implements AccessTokenValidator {

    private final JwtDecoder jwtDecoder;
    private final UserRepository userRepository;
    private final String appClientId;

    public CognitoJwtValidator(
            UserRepository userRepository,
            @Value("${app.aws.region:ap-southeast-2}") String region,
            @Value("${app.aws.cognito.user-pool-id}") String userPoolId,
            @Value("${app.aws.cognito.app-client-id}") String appClientId
    ) {
        if (!StringUtils.hasText(userPoolId) || !StringUtils.hasText(appClientId)) {
            throw new IllegalStateException("app.aws.cognito.user-pool-id and app-client-id are required when app.auth.mode=cognito");
        }
        this.userRepository = userRepository;
        this.appClientId = appClientId;
        String issuer = "https://cognito-idp." + region + ".amazonaws.com/" + userPoolId;
        String jwkSetUri = issuer + "/.well-known/jwks.json";
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        OAuth2TokenValidator<Jwt> withIssuer = JwtValidators.createDefaultWithIssuer(issuer);
        OAuth2TokenValidator<Jwt> cognitoClaims = jwt -> {
            String tokenUse = jwt.getClaimAsString("token_use");
            String clientId = jwt.getClaimAsString("client_id");
            if (!"access".equals(tokenUse) || !appClientId.equals(clientId)) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Invalid Cognito token_use or client_id", null));
            }
            return OAuth2TokenValidatorResult.success();
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(withIssuer, cognitoClaims));
        this.jwtDecoder = decoder;
    }

    @Override
    public AuthenticatedUser parseAndValidate(String token) {
        try {
            Jwt jwt = jwtDecoder.decode(token);
            String userId = jwt.getSubject();
            if (!StringUtils.hasText(userId)) {
                throw new InvalidTokenException("Missing subject in Cognito token");
            }

            String role = null;
            List<String> groups = jwt.getClaimAsStringList("cognito:groups");
            if (groups != null && !groups.isEmpty()) {
                for (String group : groups) {
                    String upper = group.toUpperCase(Locale.ROOT);
                    if ("ORGANIZER".equals(upper) || "VOLUNTEER".equals(upper)) {
                        role = upper;
                        break;
                    }
                }
            }

            String email = jwt.getClaimAsString("email");
            if (!StringUtils.hasText(role) || !StringUtils.hasText(email)) {
                User user = userRepository.findById(userId)
                        .orElseThrow(() -> new InvalidTokenException("User profile not found"));
                if (!StringUtils.hasText(role)) {
                    role = user.getRole();
                }
                if (!StringUtils.hasText(email)) {
                    email = user.getEmail();
                }
            }

            return new AuthenticatedUser(userId, email, role);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new InvalidTokenException("Invalid or expired Cognito access token");
        }
    }
}
