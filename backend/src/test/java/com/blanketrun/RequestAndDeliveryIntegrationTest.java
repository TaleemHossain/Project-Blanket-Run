package com.blanketrun;

import com.blanketrun.delivery.Delivery;
import com.blanketrun.delivery.DeliveryRepository;
import com.blanketrun.verification.ExpirationScheduler;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@TestPropertySource(properties = "app.aws.dynamodb.table-prefix=test_")
class RequestAndDeliveryIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DeliveryRepository deliveryRepository;

    @Autowired
    private ExpirationScheduler expirationScheduler;

    private String registerUser(String name, String role) throws Exception {
        String email = role.toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name,
                                "phone", "(555) 010-0000",
                                "email", email,
                                "password", "Password123!",
                                "location", "Portland, OR",
                                "latitude", 45.5152,
                                "longitude", -122.6784,
                                "role", role
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    @Test
    void requestLifecycleOfferApprovalRejectionVerificationAndBruteForceProtection() throws Exception {
        String orgToken = registerUser("Harbor House", "ORGANIZER");
        String otherOrgToken = registerUser("Other Org", "ORGANIZER");
        String volToken = registerUser("Alex Volunteer", "VOLUNTEER");

        // Volunteer cannot create request -> 403
        mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Blankets", "original", 10))))
                .andExpect(status().isForbidden());

        // Organizer creates request -> 201 with privateReferenceCode
        MvcResult createRes = mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Winter blankets",
                                "original", 10,
                                "note", "Warm beds needed",
                                "address", "18 Maple Street"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.privateReferenceCode").isNotEmpty())
                .andExpect(jsonPath("$.data.request.amount").value(10))
                .andReturn();

        String requestId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("request").get("id").asText();

        // Public feed must NOT expose privateReferenceCode
        mockMvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.privateReferenceCode").doesNotExist());

        // Non-owner organizer cannot edit -> 403
        mockMvc.perform(put("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + otherOrgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Hijacked"))))
                .andExpect(status().isForbidden());

        // Volunteer submits offer for 4 items -> PENDING_APPROVAL (request still 10)
        MvcResult offer1 = mockMvc.perform(post("/api/v1/requests/" + requestId + "/accept")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("amount", 4))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"))
                .andReturn();
        String del1Id = objectMapper.readTree(offer1.getResponse().getContentAsString())
                .get("data").get("deliveryId").asText();

        // Organizer sees pending offer in ongoing and rejects it
        mockMvc.perform(post("/api/v1/deliveries/" + del1Id + "/reject")
                        .header("Authorization", "Bearer " + orgToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));

        // Volunteer submits offer for full 10 -> Organizer approves -> request IN_PROGRESS
        MvcResult offer2 = mockMvc.perform(post("/api/v1/requests/" + requestId + "/accept")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("amount", 10))))
                .andExpect(status().isCreated())
                .andReturn();
        String del2Id = objectMapper.readTree(offer2.getResponse().getContentAsString())
                .get("data").get("deliveryId").asText();

        // Organizer approves -> code is NOT leaked to organizer, request transitions to IN_PROGRESS
        mockMvc.perform(post("/api/v1/deliveries/" + del2Id + "/approve")
                        .header("Authorization", "Bearer " + orgToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_DELIVERY"))
                .andExpect(jsonPath("$.data.remainingRequestAmount").value(0))
                .andExpect(jsonPath("$.data.code").doesNotExist());

        // Volunteer retrieves their own delivery and sees the 6-digit code
        MvcResult myDelRes = mockMvc.perform(get("/api/v1/deliveries/my")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode myList = objectMapper.readTree(myDelRes.getResponse().getContentAsString()).get("data");
        String del2Code = null;
        for (JsonNode n : myList) {
            if (del2Id.equals(n.get("deliveryId").asText())) {
                del2Code = n.get("code").asText();
            }
        }
        assertThat(del2Code).hasSize(6);

        // Wrong code -> 400; valid code -> 200 COMPLETED
        mockMvc.perform(post("/api/v1/deliveries/" + del2Id + "/verify")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("code", "000000"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/deliveries/" + del2Id + "/verify")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("code", del2Code))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // Reuse of verified code fails -> 409 Conflict
        mockMvc.perform(post("/api/v1/deliveries/" + del2Id + "/verify")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("code", del2Code))))
                .andExpect(status().isConflict());

        // Also test code-free Mark Delivered workflow & volunteer details visibility
        MvcResult createRes2 = mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Gloves", "original", 4))))
                .andExpect(status().isCreated())
                .andReturn();
        String req2Id = objectMapper.readTree(createRes2.getResponse().getContentAsString())
                .get("data").get("request").get("id").asText();

        MvcResult offer3 = mockMvc.perform(post("/api/v1/requests/" + req2Id + "/accept")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":4}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.volunteerName").value("Alex Volunteer"))
                .andExpect(jsonPath("$.data.volunteerLocation").value("Portland, OR"))
                .andReturn();
        String del3Id = objectMapper.readTree(offer3.getResponse().getContentAsString())
                .get("data").get("deliveryId").asText();

        mockMvc.perform(post("/api/v1/deliveries/" + del3Id + "/approve")
                        .header("Authorization", "Bearer " + orgToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_DELIVERY"));

        mockMvc.perform(post("/api/v1/deliveries/" + del3Id + "/deliver")
                        .header("Authorization", "Bearer " + orgToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    @Test
    void concurrentOfferApprovalPreventsOverAllocation() throws Exception {
        String orgToken = registerUser("Concurrent Org", "ORGANIZER");
        MvcResult createRes = mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Coats", "original", 12))))
                .andExpect(status().isCreated())
                .andReturn();

        String requestId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("request").get("id").asText();

        List<String> deliveryIds = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            String vt = registerUser("Vol " + i, "VOLUNTEER");
            MvcResult offer = mockMvc.perform(post("/api/v1/requests/" + requestId + "/accept")
                            .header("Authorization", "Bearer " + vt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"amount\":5}"))
                    .andExpect(status().isCreated())
                    .andReturn();
            deliveryIds.add(objectMapper.readTree(offer.getResponse().getContentAsString())
                    .get("data").get("deliveryId").asText());
        }

        ExecutorService pool = Executors.newFixedThreadPool(5);
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (String delId : deliveryIds) {
            tasks.add(() -> mockMvc.perform(post("/api/v1/deliveries/" + delId + "/approve")
                            .header("Authorization", "Bearer " + orgToken))
                    .andReturn().getResponse().getStatus());
        }

        List<Future<Integer>> futures = pool.invokeAll(tasks);
        pool.shutdown();

        int successes = 0;
        int conflicts = 0;
        for (Future<Integer> f : futures) {
            int status = f.get();
            if (status == 200) successes++;
            else if (status == 409) conflicts++;
        }

        assertThat(successes).isEqualTo(2);
        assertThat(conflicts).isEqualTo(3);

        mockMvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + orgToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(2));
    }

    @Test
    void expiredDeliveryRestoresQuantityIdempotently() throws Exception {
        String orgToken = registerUser("Expiry Org", "ORGANIZER");
        String volToken = registerUser("Expiry Vol", "VOLUNTEER");

        MvcResult createRes = mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Tents", "original", 5))))
                .andExpect(status().isCreated())
                .andReturn();
        String requestId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("request").get("id").asText();

        MvcResult offerRes = mockMvc.perform(post("/api/v1/requests/" + requestId + "/accept")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":5}"))
                .andExpect(status().isCreated())
                .andReturn();
        String deliveryId = objectMapper.readTree(offerRes.getResponse().getContentAsString())
                .get("data").get("deliveryId").asText();

        mockMvc.perform(post("/api/v1/deliveries/" + deliveryId + "/approve")
                        .header("Authorization", "Bearer " + orgToken))
                .andExpect(status().isOk());

        // Backdate expiresAt to simulate 24 hours elapsed
        Delivery delivery = deliveryRepository.findById(deliveryId).orElseThrow();
        delivery.setExpiresAt(Instant.now().minusSeconds(60).toString());
        deliveryRepository.save(delivery);

        expirationScheduler.processExpiredAllocations();
        expirationScheduler.processExpiredAllocations();

        mockMvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + orgToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(5))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        assertThat(deliveryRepository.findById(deliveryId)).isPresent()
                .get().extracting(Delivery::getStatus).isEqualTo("EXPIRED");
    }

    @Test
    void bruteForceVerificationLocksAfterFiveFailures() throws Exception {
        String orgToken = registerUser("Lock Org", "ORGANIZER");
        String volToken = registerUser("Lock Vol", "VOLUNTEER");

        MvcResult createRes = mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Socks", "original", 10))))
                .andReturn();
        String requestId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("request").get("id").asText();

        MvcResult offerRes = mockMvc.perform(post("/api/v1/requests/" + requestId + "/accept")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":3}"))
                .andReturn();
        String deliveryId = objectMapper.readTree(offerRes.getResponse().getContentAsString())
                .get("data").get("deliveryId").asText();

        mockMvc.perform(post("/api/v1/deliveries/" + deliveryId + "/approve")
                        .header("Authorization", "Bearer " + orgToken))
                .andExpect(status().isOk());

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/deliveries/" + deliveryId + "/verify")
                            .header("Authorization", "Bearer " + orgToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\":\"000000\"}"))
                    .andExpect(status().isBadRequest());
        }

        mockMvc.perform(post("/api/v1/deliveries/" + deliveryId + "/verify")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"000000\"}"))
                .andExpect(status().isTooManyRequests());
    }
}
