package com.blanketrun;

import com.blanketrun.chat.dto.ChatMessageResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("local")
@TestPropertySource(properties = "app.aws.dynamodb.table-prefix=test_")
class ChatNotificationAndMapIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record AuthInfo(String userId, String token) {}

    private AuthInfo registerUser(String name, String role, double lat, double lng) throws Exception {
        String email = role.toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name,
                                "phone", "(555) 010-0000",
                                "email", email,
                                "password", "Password123!",
                                "location", "Portland, OR",
                                "latitude", lat,
                                "longitude", lng,
                                "role", role
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).get("data");
        return new AuthInfo(data.get("user").get("userId").asText(), data.get("accessToken").asText());
    }

    @Test
    void chatMembershipWebSocketMessagingNotificationsAndNearbyMap() throws Exception {
        AuthInfo vol = registerUser("Chat Vol", "VOLUNTEER", 45.5152, -122.6784);
        AuthInfo org = registerUser("Chat Org", "ORGANIZER", 45.5202, -122.6742);
        AuthInfo outsider = registerUser("Outsider", "VOLUNTEER", 45.5180, -122.6750);

        // Create 1-to-1 conversation (calling twice returns same conversationId)
        MvcResult c1 = mockMvc.perform(post("/api/v1/chat/conversations")
                        .header("Authorization", "Bearer " + vol.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("recipientId", org.userId()))))
                .andExpect(status().isCreated())
                .andReturn();
        String convId = objectMapper.readTree(c1.getResponse().getContentAsString())
                .get("data").get("conversationId").asText();

        MvcResult c2 = mockMvc.perform(post("/api/v1/chat/conversations")
                        .header("Authorization", "Bearer " + org.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("recipientId", vol.userId()))))
                .andExpect(status().isCreated())
                .andReturn();
        String convId2 = objectMapper.readTree(c2.getResponse().getContentAsString())
                .get("data").get("conversationId").asText();
        assertThat(convId2).isEqualTo(convId);

        // Outsider cannot read conversation -> 403 Forbidden
        mockMvc.perform(get("/api/v1/chat/conversations/" + convId + "/messages")
                        .header("Authorization", "Bearer " + outsider.token()))
                .andExpect(status().isForbidden());

        // WebSocket STOMP: unauthenticated CONNECT fails
        WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
        String wsUrl = "ws://localhost:" + port + "/ws";

        assertThatThrownBy(() -> stompClient.connectAsync(wsUrl, new StompSessionHandlerAdapter() {})
                .get(3, TimeUnit.SECONDS)).isInstanceOf(Exception.class);

        // Authenticated STOMP CONNECT for org (receiver) and vol (sender)
        StompHeaders orgHeaders = new StompHeaders();
        orgHeaders.add(HttpHeaders.AUTHORIZATION, "Bearer " + org.token());
        StompSession orgSession = stompClient.connectAsync(wsUrl, new WebSocketHttpHeaders(), orgHeaders,
                new StompSessionHandlerAdapter() {}).get(5, TimeUnit.SECONDS);

        BlockingQueue<ChatMessageResponse> receivedQueue = new LinkedBlockingQueue<>();
        orgSession.subscribe("/user/queue/messages", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageResponse.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedQueue.offer((ChatMessageResponse) payload);
            }
        });

        StompHeaders volHeaders = new StompHeaders();
        volHeaders.add(HttpHeaders.AUTHORIZATION, "Bearer " + vol.token());
        StompSession volSession = stompClient.connectAsync(wsUrl, new WebSocketHttpHeaders(), volHeaders,
                new StompSessionHandlerAdapter() {}).get(5, TimeUnit.SECONDS);

        // Small pause to ensure subscription registration completes
        Thread.sleep(200);

        volSession.send("/app/chat.send", Map.of("conversationId", convId, "content", "On my way with blankets!"));

        ChatMessageResponse pushed = receivedQueue.poll(5, TimeUnit.SECONDS);
        assertThat(pushed).isNotNull();
        assertThat(pushed.senderId()).isEqualTo(vol.userId());
        assertThat(pushed.content()).isEqualTo("On my way with blankets!");

        // Verify persisted message history & mark read
        mockMvc.perform(get("/api/v1/chat/conversations/" + convId + "/messages")
                        .header("Authorization", "Bearer " + org.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].content").value("On my way with blankets!"));

        mockMvc.perform(post("/api/v1/chat/conversations/" + convId + "/read")
                        .header("Authorization", "Bearer " + org.token()))
                .andExpect(status().isOk());

        orgSession.disconnect();
        volSession.disconnect();

        // Create request -> generates notification on accept -> verify nearby map
        MvcResult reqRes = mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + org.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Map Blankets",
                                "original", 5,
                                "latitude", 45.5202,
                                "longitude", -122.6742
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String reqId = objectMapper.readTree(reqRes.getResponse().getContentAsString())
                .get("data").get("request").get("id").asText();

        mockMvc.perform(post("/api/v1/requests/" + reqId + "/accept")
                        .header("Authorization", "Bearer " + vol.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":2}"))
                .andExpect(status().isCreated());

        // Organizer has notification
        mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + org.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].type").value("OFFER_RECEIVED"));

        // Nearby map returns volunteers, organizers, and requests within 10km
        mockMvc.perform(get("/api/v1/map/nearby?lat=45.5152&lng=-122.6784&radiusKm=10&size=100")
                        .header("Authorization", "Bearer " + vol.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.volunteers").isArray())
                .andExpect(jsonPath("$.data.organizers").isArray())
                .andExpect(jsonPath("$.data.requests[?(@.id=='" + reqId + "')]").exists());

        // Invalid latitude -> 400 Bad Request
        mockMvc.perform(get("/api/v1/map/nearby?lat=200&lng=-122.6784")
                        .header("Authorization", "Bearer " + vol.token()))
                .andExpect(status().isBadRequest());
    }
}
