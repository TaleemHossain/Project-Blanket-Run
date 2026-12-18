package com.blanketrun.storage;

import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.common.ApiResponse;
import com.blanketrun.storage.dto.PresignedUploadRequest;
import com.blanketrun.storage.dto.PresignedUploadResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/files")
@Tag(name = "Image & File Storage", description = "Pre-signed S3 / local image upload and view URL generation")
public class FileController {

    private final StorageService storageService;

    public FileController(StorageService storageService) {
        this.storageService = storageService;
    }

    @PostMapping("/presigned-upload")
    @Operation(
            summary = "Generate a pre-signed PUT upload URL",
            description = "Supports requests and inventory images (JPEG, PNG, WebP up to 5 MB). Returns a backend-generated objectKey and pre-signed PUT URL."
    )
    public ResponseEntity<ApiResponse<PresignedUploadResponse>> createPresignedUpload(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody PresignedUploadRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Pre-signed upload URL generated",
                storageService.generatePresignedUpload(currentUser.userId(), request)));
    }

    @GetMapping("/view-url")
    @Operation(summary = "Get a temporary view URL for an uploaded image key")
    public ResponseEntity<ApiResponse<Map<String, String>>> getViewUrl(@RequestParam String key) {
        return ResponseEntity.ok(ApiResponse.ok(
                "View URL generated",
                Map.of("url", storageService.generateViewUrl(key))));
    }
}
