package com.blanketrun;

import com.blanketrun.claim.ClaimRepository;
import com.blanketrun.claim.InventoryClaim;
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
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@TestPropertySource(properties = "app.aws.dynamodb.table-prefix=test_")
class InventoryAndClaimIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ClaimRepository claimRepository;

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
    void inventoryCrudAndClaimApprovalVerificationWorkflow() throws Exception {
        String volToken = registerUser("Vol Inventory", "VOLUNTEER");
        String otherVolToken = registerUser("Other Vol", "VOLUNTEER");
        String orgToken = registerUser("Org Claimer", "ORGANIZER");

        // Volunteer adds inventory
        MvcResult invRes = mockMvc.perform(post("/api/v1/inventory")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Clean wool blankets",
                                "amount", 10,
                                "unit", "items",
                                "note", "Washed and folded"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.amount").value(10))
                .andReturn();
        String invId = objectMapper.readTree(invRes.getResponse().getContentAsString())
                .get("data").get("id").asText();

        // Other volunteer cannot edit -> 403
        mockMvc.perform(put("/api/v1/inventory/" + invId)
                        .header("Authorization", "Bearer " + otherVolToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Stolen"))))
                .andExpect(status().isForbidden());

        // Organizer submits claim for 4 items -> PENDING_APPROVAL (inventory still 10)
        MvcResult claimRes = mockMvc.perform(post("/api/v1/inventory/" + invId + "/claim")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":4}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"))
                .andReturn();
        String claimId = objectMapper.readTree(claimRes.getResponse().getContentAsString())
                .get("data").get("claimId").asText();

        // Volunteer approves claim -> inventory becomes 6, code generated
        MvcResult approveRes = mockMvc.perform(post("/api/v1/claims/" + claimId + "/approve")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED_PENDING_DELIVERY"))
                .andExpect(jsonPath("$.data.code").isNotEmpty())
                .andReturn();
        String code = objectMapper.readTree(approveRes.getResponse().getContentAsString())
                .get("data").get("code").asText();

        mockMvc.perform(get("/api/v1/inventory/" + invId)
                        .header("Authorization", "Bearer " + orgToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(6));

        // Organizer verifies claim with code -> COMPLETED
        mockMvc.perform(post("/api/v1/claims/" + claimId + "/verify")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // Second claim for 5 items -> rejected by volunteer
        MvcResult claim2Res = mockMvc.perform(post("/api/v1/inventory/" + invId + "/claim")
                        .header("Authorization", "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":5}"))
                .andExpect(status().isCreated())
                .andReturn();
        String claim2Id = objectMapper.readTree(claim2Res.getResponse().getContentAsString())
                .get("data").get("claimId").asText();

        mockMvc.perform(post("/api/v1/claims/" + claim2Id + "/reject")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));

        // Delete inventory
        mockMvc.perform(delete("/api/v1/inventory/" + invId)
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk());
    }

    @Test
    void competingClaimsCannotOverAllocateOnApprovalAndExpiredClaimRestoresInventory() throws Exception {
        String volToken = registerUser("Vol Compete", "VOLUNTEER");
        String org1Token = registerUser("Org 1", "ORGANIZER");
        String org2Token = registerUser("Org 2", "ORGANIZER");

        MvcResult invRes = mockMvc.perform(post("/api/v1/inventory")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Food packets", "amount", 8))))
                .andExpect(status().isCreated())
                .andReturn();
        String invId = objectMapper.readTree(invRes.getResponse().getContentAsString())
                .get("data").get("id").asText();

        MvcResult c1Res = mockMvc.perform(post("/api/v1/inventory/" + invId + "/claim")
                        .header("Authorization", "Bearer " + org1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":6}"))
                .andReturn();
        String c1Id = objectMapper.readTree(c1Res.getResponse().getContentAsString()).get("data").get("claimId").asText();

        MvcResult c2Res = mockMvc.perform(post("/api/v1/inventory/" + invId + "/claim")
                        .header("Authorization", "Bearer " + org2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":6}"))
                .andReturn();
        String c2Id = objectMapper.readTree(c2Res.getResponse().getContentAsString()).get("data").get("claimId").asText();

        // Approve c1 -> succeeds (remaining 2)
        mockMvc.perform(post("/api/v1/claims/" + c1Id + "/approve")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk());

        // Approve c2 -> 409 Conflict (only 2 left, requested 6)
        mockMvc.perform(post("/api/v1/claims/" + c2Id + "/approve")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isConflict());

        // Expire c1 -> restores 6 back to 8, idempotently
        InventoryClaim c1 = claimRepository.findById(c1Id).orElseThrow();
        c1.setExpiresAt(Instant.now().minusSeconds(60).toString());
        claimRepository.save(c1);

        expirationScheduler.processExpiredAllocations();
        expirationScheduler.processExpiredAllocations();

        mockMvc.perform(get("/api/v1/inventory/" + invId)
                        .header("Authorization", "Bearer " + org1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(8));
        assertThat(claimRepository.findById(c1Id)).isPresent()
                .get().extracting(InventoryClaim::getStatus).isEqualTo("EXPIRED");
    }
}
