package com.blanketrun.storage;

import com.blanketrun.common.ForbiddenException;
import com.blanketrun.common.ResourceNotFoundException;
import com.blanketrun.storage.dto.PresignedUploadRequest;
import com.blanketrun.storage.dto.PresignedUploadResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Service
@Profile("local")
public class LocalStorageService implements StorageService {

    private final Path rootDir;

    public LocalStorageService(@Value("${app.aws.s3.local-storage-dir:/tmp/blanket-run-uploads}") String localDir) {
        this.rootDir = Path.of(localDir).toAbsolutePath().normalize();
    }

    @Override
    public PresignedUploadResponse generatePresignedUpload(String userId, PresignedUploadRequest request) {
        String contentType = ImageUploadRules.normalizeAndValidateContentType(request.contentType());
        ImageUploadRules.validateFileSize(request.fileSizeBytes());

        String objectKey = ImageUploadRules.generateObjectKey(request.resourceType(), userId, contentType);
        String uploadUrl = "/api/v1/files/local-upload/" + objectKey;

        return new PresignedUploadResponse(
                objectKey,
                uploadUrl,
                "PUT",
                600L,
                Map.of("Content-Type", contentType)
        );
    }

    @Override
    public String generateViewUrl(String objectKey) {
        Path filePath = resolveSafePath(objectKey);
        if (!Files.exists(filePath)) {
            throw new ResourceNotFoundException("Image not found");
        }
        return "/api/v1/files/local/" + objectKey;
    }

    @Override
    public void validateAndVerifyOwnedKeys(String userId, String resourceType, List<String> objectKeys) {
        if (objectKeys == null || objectKeys.isEmpty()) {
            return;
        }
        ImageUploadRules.validateKeyListAndOwnership(userId, resourceType, objectKeys);

        for (String key : objectKeys) {
            Path filePath = resolveSafePath(key);
            Path metaPath = resolveSafePath(key + ".meta");
            if (!Files.exists(filePath) || !Files.exists(metaPath)) {
                throw new IllegalArgumentException("Uploaded image not found for key: " + key);
            }
            try {
                String contentType = Files.readString(metaPath).trim();
                ImageUploadRules.normalizeAndValidateContentType(contentType);
                ImageUploadRules.validateFileSize(Files.size(filePath));
            } catch (IOException ex) {
                throw new IllegalStateException("Failed to verify local image metadata", ex);
            }
        }
    }

    public void storeLocalObject(String userId, String objectKey, String contentType, byte[] bytes) {
        String normalizedType = ImageUploadRules.normalizeAndValidateContentType(contentType);
        ImageUploadRules.validateFileSize((long) bytes.length);

        String[] parts = objectKey.split("/");
        if (parts.length != 3 || !parts[1].equals(userId)) {
            throw new ForbiddenException("You do not have permission to upload to this key");
        }
        ImageUploadRules.normalizeResourceType(parts[0]);

        Path filePath = resolveSafePath(objectKey);
        Path metaPath = resolveSafePath(objectKey + ".meta");
        try {
            Files.createDirectories(filePath.getParent());
            Files.write(filePath, bytes);
            Files.writeString(metaPath, normalizedType);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store uploaded file locally", ex);
        }
    }

    public LocalStoredObject loadLocalObject(String objectKey) {
        Path filePath = resolveSafePath(objectKey);
        Path metaPath = resolveSafePath(objectKey + ".meta");
        if (!Files.exists(filePath) || !Files.exists(metaPath)) {
            throw new ResourceNotFoundException("Image not found");
        }
        try {
            return new LocalStoredObject(Files.readString(metaPath).trim(), Files.readAllBytes(filePath));
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read local image", ex);
        }
    }

    private Path resolveSafePath(String objectKey) {
        Path resolved = rootDir.resolve(objectKey).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new ForbiddenException("Invalid object key path");
        }
        return resolved;
    }

    public record LocalStoredObject(String contentType, byte[] bytes) {
    }
}
