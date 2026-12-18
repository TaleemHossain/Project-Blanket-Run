package com.blanketrun.storage;

import com.blanketrun.storage.dto.PresignedUploadRequest;
import com.blanketrun.storage.dto.PresignedUploadResponse;

import java.util.List;

public interface StorageService {

    PresignedUploadResponse generatePresignedUpload(String userId, PresignedUploadRequest request);

    String generateViewUrl(String objectKey);

    void validateAndVerifyOwnedKeys(String userId, String resourceType, List<String> objectKeys);
}
