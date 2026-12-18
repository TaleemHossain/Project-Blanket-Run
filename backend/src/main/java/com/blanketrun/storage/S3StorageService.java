package com.blanketrun.storage;

import com.blanketrun.storage.dto.PresignedUploadRequest;
import com.blanketrun.storage.dto.PresignedUploadResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
@Profile("aws")
public class S3StorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final String bucketName;
    private final long presignExpirationMinutes;

    public S3StorageService(
            S3Client s3Client,
            S3Presigner s3Presigner,
            @Value("${app.aws.s3.bucket-name:}") String bucketName,
            @Value("${app.aws.s3.presigned-url-expiration-minutes:10}") long presignExpirationMinutes
    ) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.bucketName = bucketName;
        this.presignExpirationMinutes = presignExpirationMinutes;
    }

    @Override
    public PresignedUploadResponse generatePresignedUpload(String userId, PresignedUploadRequest request) {
        requireBucketConfigured();
        String contentType = ImageUploadRules.normalizeAndValidateContentType(request.contentType());
        ImageUploadRules.validateFileSize(request.fileSizeBytes());

        String objectKey = ImageUploadRules.generateObjectKey(request.resourceType(), userId, contentType);
        Duration expiration = Duration.ofMinutes(presignExpirationMinutes);

        // Private bucket: never attach public ACLs
        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(objectKey)
                .contentType(contentType)
                .contentLength(request.fileSizeBytes())
                .build();

        PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
                .signatureDuration(expiration)
                .putObjectRequest(putRequest)
                .build();

        PresignedPutObjectRequest presigned = s3Presigner.presignPutObject(presignRequest);
        log.debug("Generated S3 presigned upload key '{}' for user '{}'", objectKey, userId);

        return new PresignedUploadResponse(
                objectKey,
                presigned.url().toString(),
                "PUT",
                expiration.toSeconds(),
                Map.of("Content-Type", contentType)
        );
    }

    @Override
    public String generateViewUrl(String objectKey) {
        requireBucketConfigured();
        if (objectKey == null || objectKey.contains("..")) {
            throw new IllegalArgumentException("Invalid object key");
        }
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(presignExpirationMinutes))
                .getObjectRequest(GetObjectRequest.builder().bucket(bucketName).key(objectKey).build())
                .build();
        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    @Override
    public void validateAndVerifyOwnedKeys(String userId, String resourceType, List<String> objectKeys) {
        if (objectKeys == null || objectKeys.isEmpty()) {
            return;
        }
        requireBucketConfigured();
        ImageUploadRules.validateKeyListAndOwnership(userId, resourceType, objectKeys);

        for (String key : objectKeys) {
            try {
                HeadObjectResponse head = s3Client.headObject(HeadObjectRequest.builder()
                        .bucket(bucketName)
                        .key(key)
                        .build());

                ImageUploadRules.normalizeAndValidateContentType(head.contentType());
                ImageUploadRules.validateFileSize(head.contentLength());
            } catch (NoSuchKeyException ex) {
                throw new IllegalArgumentException("Uploaded image not found in S3 for key: " + key);
            } catch (S3Exception ex) {
                if (ex.statusCode() == 404 || ex.statusCode() == 403) {
                    throw new IllegalArgumentException("Uploaded image not accessible or not found in S3 for key: " + key);
                }
                throw ex;
            }
        }
    }

    private void requireBucketConfigured() {
        if (!StringUtils.hasText(bucketName)) {
            throw new IllegalStateException("AWS_S3_BUCKET is not configured");
        }
    }
}
