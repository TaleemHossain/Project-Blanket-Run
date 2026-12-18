package com.blanketrun.storage;

import com.blanketrun.common.ForbiddenException;
import com.blanketrun.storage.dto.PresignedUploadRequest;
import com.blanketrun.storage.dto.PresignedUploadResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.http.SdkHttpMethod;
import software.amazon.awssdk.http.SdkHttpRequest;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class S3StorageServiceUnitTest {

    @Mock
    private S3Client s3Client;

    @Mock
    private S3Presigner s3Presigner;

    private S3StorageService s3StorageService;

    @BeforeEach
    void setUp() {
        s3StorageService = new S3StorageService(s3Client, s3Presigner, "blanket-run-private-bucket", 10);
    }

    @Test
    void generatesPrivatePresignedPutUrlWithUserAndResourceNamespace() throws Exception {
        PresignedPutObjectRequest mockPresigned = mock(PresignedPutObjectRequest.class);
        when(mockPresigned.url()).thenReturn(URI.create("https://blanket-run-private-bucket.s3.us-west-2.amazonaws.com/requests/usr_1/test.jpg?X-Amz-Signature=abc").toURL());
        when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(mockPresigned);

        PresignedUploadResponse response = s3StorageService.generatePresignedUpload(
                "usr_1",
                new PresignedUploadRequest("requests", "image/jpeg", 204800L)
        );

        assertThat(response.objectKey()).startsWith("requests/usr_1/").endsWith(".jpg");
        assertThat(response.method()).isEqualTo("PUT");
        assertThat(response.requiredHeaders()).containsEntry("Content-Type", "image/jpeg");

        ArgumentCaptor<PutObjectPresignRequest> captor = ArgumentCaptor.forClass(PutObjectPresignRequest.class);
        verify(s3Presigner).presignPutObject(captor.capture());
        assertThat(captor.getValue().putObjectRequest().acl()).isNull(); // Never public ACL
        assertThat(captor.getValue().putObjectRequest().bucket()).isEqualTo("blanket-run-private-bucket");
    }

    @Test
    void rejectsInvalidMimeTypesAndExcessiveSizes() {
        assertThatThrownBy(() -> s3StorageService.generatePresignedUpload(
                "usr_1", new PresignedUploadRequest("requests", "application/pdf", 1024L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported image type");

        assertThatThrownBy(() -> s3StorageService.generatePresignedUpload(
                "usr_1", new PresignedUploadRequest("inventory", "image/png", 6L * 1024 * 1024)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5 MB");
    }

    @Test
    void verifiesOwnershipAndS3HeadMetadataBeforeAssociatingKeys() {
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder()
                        .contentType("image/webp")
                        .contentLength(102400L)
                        .build());

        s3StorageService.validateAndVerifyOwnedKeys("usr_1", "inventory", List.of("inventory/usr_1/abc.webp"));

        assertThatThrownBy(() -> s3StorageService.validateAndVerifyOwnedKeys(
                "usr_1", "inventory", List.of("inventory/usr_other/abc.webp")))
                .isInstanceOf(ForbiddenException.class);

        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("Missing").build());
        assertThatThrownBy(() -> s3StorageService.validateAndVerifyOwnedKeys(
                "usr_1", "inventory", List.of("inventory/usr_1/missing.webp")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not found in S3");
    }
}
