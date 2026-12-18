package com.blanketrun;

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

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@TestPropertySource(properties = "app.aws.dynamodb.table-prefix=test_")
class FileUploadIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record AuthInfo(String userId, String token) {}

    private AuthInfo registerUser(String name, String role) throws Exception {
        String email = role.toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name,
                                "phone", "(555) 010-0000",
                                "email", email,
                                "password", "Password123!",
                                "location", "Portland, OR",
                                "role", role
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).get("data");
        return new AuthInfo(data.get("user").get("userId").asText(), data.get("accessToken").asText());
    }

    @Test
    void localPresignedUploadAndRequestAttachmentWorkflow() throws Exception {
        AuthInfo org = registerUser("Upload Org", "ORGANIZER");
        AuthInfo otherOrg = registerUser("Other Org", "ORGANIZER");

        // 1. Invalid file type -> 400
        mockMvc.perform(post("/api/v1/files/presigned-upload")
                        .header("Authorization", "Bearer " + org.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "resourceType", "requests",
                                "contentType", "image/gif",
                                "fileSizeBytes", 1024
                        ))))
                .andExpect(status().isBadRequest());

        // 2. Excessive file size (> 5 MB) -> 400
        mockMvc.perform(post("/api/v1/files/presigned-upload")
                        .header("Authorization", "Bearer " + org.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "resourceType", "requests",
                                "contentType", "image/png",
                                "fileSizeBytes", 6_000_000
                        ))))
                .andExpect(status().isBadRequest());

        // 3. Valid presigned upload request -> returns uploadUrl & objectKey
        MvcResult presignRes = mockMvc.perform(post("/api/v1/files/presigned-upload")
                        .header("Authorization", "Bearer " + org.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "resourceType", "requests",
                                "contentType", "image/jpeg",
                                "fileSizeBytes", 12
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.objectKey").isNotEmpty())
                .andExpect(jsonPath("$.data.uploadUrl").isNotEmpty())
                .andReturn();

        JsonNode presignData = objectMapper.readTree(presignRes.getResponse().getContentAsString()).get("data");
        String objectKey = presignData.get("objectKey").asText();
        String uploadUrl = presignData.get("uploadUrl").asText();

        byte[] fakeJpeg = new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12};

        // 4. Other user cannot upload to org's presigned URL -> 403
        mockMvc.perform(put(uploadUrl)
                        .header("Authorization", "Bearer " + otherOrg.token())
                        .contentType(MediaType.IMAGE_JPEG)
                        .content(fakeJpeg))
                .andExpect(status().isForbidden());

        // 5. Owner uploads image -> 200
        mockMvc.perform(put(uploadUrl)
                        .header("Authorization", "Bearer " + org.token())
                        .contentType(MediaType.IMAGE_JPEG)
                        .content(fakeJpeg))
                .andExpect(status().isOk());

        // 6. Other user cannot attach org's objectKey to their request -> 403
        mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + otherOrg.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Hijacked Photo Request",
                                "original", 5,
                                "imageUrls", List.of(objectKey)
                        ))))
                .andExpect(status().isForbidden());

        // 7. Owner attaches objectKey to request -> 201
        mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + org.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Photo Blankets",
                                "original", 5,
                                "imageUrls", List.of(objectKey)
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.request.imageUrls[0]").value(objectKey));

        // 8. Download uploaded image locally
        mockMvc.perform(get("/api/v1/files/local/" + objectKey)
                        .header("Authorization", "Bearer " + org.token()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(fakeJpeg));
    }
}
