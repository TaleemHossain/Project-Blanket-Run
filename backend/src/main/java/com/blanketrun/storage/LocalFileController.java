package com.blanketrun.storage;

import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Profile("local")
@RequestMapping("/api/v1/files")
public class LocalFileController {

    private final LocalStorageService localStorageService;

    public LocalFileController(LocalStorageService localStorageService) {
        this.localStorageService = localStorageService;
    }

    @PutMapping("/local-upload/{resourceType}/{userId}/{filename}")
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadLocal(
            @PathVariable String resourceType,
            @PathVariable String userId,
            @PathVariable String filename,
            HttpServletRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestBody byte[] body
    ) {
        String objectKey = resourceType + "/" + userId + "/" + filename;
        localStorageService.storeLocalObject(currentUser.userId(), objectKey, request.getContentType(), body);
        return ResponseEntity.ok(ApiResponse.ok("File uploaded locally", Map.of("objectKey", objectKey)));
    }

    @GetMapping("/local/{resourceType}/{userId}/{filename}")
    public ResponseEntity<byte[]> downloadLocal(
            @PathVariable String resourceType,
            @PathVariable String userId,
            @PathVariable String filename
    ) {
        String objectKey = resourceType + "/" + userId + "/" + filename;
        LocalStorageService.LocalStoredObject stored = localStorageService.loadLocalObject(objectKey);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.contentType()))
                .body(stored.bytes());
    }
}
