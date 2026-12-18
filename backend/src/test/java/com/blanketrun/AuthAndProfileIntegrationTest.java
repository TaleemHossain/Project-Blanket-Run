package com.blanketrun;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@TestPropertySource(properties = "app.aws.dynamodb.table-prefix=test_")
class AuthAndProfileIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${app.auth.jwt-secret}")
    private String jwtSecret;

    @Test
    void volunteerRegistrationLoginProfileAndLogoutFlow() throws Exception {
        String email = "vol-" + UUID.randomUUID() + "@example.com";

        // 1. Volunteer registration
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Alex Morgan",
                                "phone", "(555) 010-2486",
                                "email", email,
                                "password", "Password123!",
                                "location", "Portland, Oregon",
                                "role", "Volunteer"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.user.role").value("VOLUNTEER"))
                .andExpect(jsonPath("$.data.user.accountStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.user.initials").value("AM"))
                .andReturn();

        JsonNode regData = objectMapper.readTree(regResult.getResponse().getContentAsString()).get("data");
        String userId = regData.get("user").get("userId").asText();

        // 3. Duplicate email registration -> 409 Conflict
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Duplicate",
                                "phone", "(555) 000-0000",
                                "email", email.toUpperCase(),
                                "password", "Password123!",
                                "location", "Portland",
                                "role", "VOLUNTEER"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));

        // 5. Incorrect password -> 401 Unauthorized
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "WrongPassword!"
                        ))))
                .andExpect(status().isUnauthorized());

        // 4. Successful login -> 200 OK
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "Password123!"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        JsonNode loginData = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("data");
        String accessToken = loginData.get("accessToken").asText();
        String refreshToken = loginData.get("refreshToken").asText();

        // 6. Protected endpoint without token -> 401
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());

        // 7. Protected endpoint with valid token -> 200
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(email))
                .andExpect(jsonPath("$.data.role").value("VOLUNTEER"));

        // 8. Expired / invalid JWT -> 401
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());

        String expiredJwt = Jwts.builder()
                .subject(userId)
                .claim("email", email)
                .claim("role", "VOLUNTEER")
                .issuedAt(Date.from(Instant.now().minusSeconds(7200)))
                .expiration(Date.from(Instant.now().minusSeconds(3600)))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + expiredJwt))
                .andExpect(status().isUnauthorized());

        // 11. Profile update (including ignoring attempted role escalation) & location update
        mockMvc.perform(put("/api/v1/users/me")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Alex M. Updated",
                                  "phone": "(555) 999-8888",
                                  "location": "Pearl District, Portland",
                                  "role": "ORGANIZER"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Alex M. Updated"))
                .andExpect(jsonPath("$.data.role").value("VOLUNTEER"));

        mockMvc.perform(patch("/api/v1/users/me/location")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "latitude", 45.5231,
                                "longitude", -122.6765,
                                "location", "Old Town, Portland"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.latitude").value(45.5231))
                .andExpect(jsonPath("$.data.location").value("Old Town, Portland"));

        // 12. Unauthorized access to another user's profile -> 403 Forbidden
        String otherUserId = "usr_" + UUID.randomUUID();
        mockMvc.perform(get("/api/v1/users/" + otherUserId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/users/" + otherUserId)
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Hacker",
                                "phone", "000",
                                "location", "Nowhere"
                        ))))
                .andExpect(status().isForbidden());

        // 10. Logout & refresh-token revocation
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshTokenRotationAndReusePrevention() throws Exception {
        String email = "rot-" + UUID.randomUUID() + "@example.com";

        MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Harbor House",
                                "phone", "(555) 013-2048",
                                "email", email,
                                "password", "Password123!",
                                "location", "18 Maple Street",
                                "role", "Organizer"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.user.role").value("ORGANIZER"))
                .andReturn();

        String token1 = objectMapper.readTree(reg.getResponse().getContentAsString())
                .get("data").get("refreshToken").asText();

        // First refresh succeeds and rotates token1 -> token2
        MvcResult ref1 = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", token1))))
                .andExpect(status().isOk())
                .andReturn();

        String token2 = objectMapper.readTree(ref1.getResponse().getContentAsString())
                .get("data").get("refreshToken").asText();
        assertThat(token2).isNotEqualTo(token1);

        // Replaying old token1 -> 401 AND revokes entire family (including token2)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", token1))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", token2))))
                .andExpect(status().isUnauthorized());
    }
}
