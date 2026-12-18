package com.blanketrun.storage;

import com.blanketrun.common.ForbiddenException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ImageUploadRules {

    public static final long MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L; // 5 MB
    public static final int MAX_IMAGES_PER_ENTITY = 3;

    public static final Set<String> ALLOWED_RESOURCE_TYPES = Set.of("requests", "inventory");

    private static final Map<String, String> CONTENT_TYPE_EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp"
    );

    private ImageUploadRules() {
    }

    public static String normalizeResourceType(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Resource type is required");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_RESOURCE_TYPES.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported resourceType. Allowed values: requests, inventory");
        }
        return normalized;
    }

    public static String normalizeAndValidateContentType(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Content-Type is required");
        }
        String normalized = raw.split(";")[0].trim().toLowerCase(Locale.ROOT);
        if (!CONTENT_TYPE_EXTENSIONS.containsKey(normalized)) {
            throw new IllegalArgumentException("Unsupported image type. Allowed types: image/jpeg, image/png, image/webp");
        }
        return normalized;
    }

    public static void validateFileSize(Long sizeBytes) {
        if (sizeBytes == null || sizeBytes <= 0 || sizeBytes > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Image size must be between 1 byte and 5 MB");
        }
    }

    public static String generateObjectKey(String resourceType, String userId, String contentType) {
        String type = normalizeResourceType(resourceType);
        String ext = CONTENT_TYPE_EXTENSIONS.get(normalizeAndValidateContentType(contentType));
        return type + "/" + userId + "/" + UUID.randomUUID() + "." + ext;
    }

    public static void validateKeyListAndOwnership(String userId, String resourceType, List<String> objectKeys) {
        if (objectKeys == null || objectKeys.isEmpty()) {
            return;
        }
        if (objectKeys.size() > MAX_IMAGES_PER_ENTITY) {
            throw new IllegalArgumentException("At most " + MAX_IMAGES_PER_ENTITY + " images are allowed");
        }
        String expectedPrefix = normalizeResourceType(resourceType) + "/" + userId + "/";
        for (String key : objectKeys) {
            if (key == null || !key.startsWith(expectedPrefix) || key.contains("..")) {
                throw new ForbiddenException("You do not own image key: " + key);
            }
        }
    }
}
