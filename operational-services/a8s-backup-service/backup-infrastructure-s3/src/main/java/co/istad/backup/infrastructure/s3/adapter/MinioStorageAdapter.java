package co.istad.backup.infrastructure.s3.adapter;

import co.istad.backup.service.port.output.StoragePort;
import io.minio.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

@Slf4j
@Component
public class MinioStorageAdapter implements StoragePort {

    private final MinioClient minioClient;

    public MinioStorageAdapter(
            @Value("${a8s.minio.endpoint:http://100.105.135.56:9000}") String endpoint,
            @Value("${a8s.minio.access-key:minioadmin}") String accessKey,
            @Value("${a8s.minio.secret-key:minioadmin}") String secretKey
    ) {
        this.minioClient = MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }

    @Override
    public void uploadBackupArtifact(String bucket, String objectKey, byte[] data) {
        try {
            boolean found = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!found) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
            try (ByteArrayInputStream bais = new ByteArrayInputStream(data)) {
                minioClient.putObject(
                        PutObjectArgs.builder()
                                .bucket(bucket)
                                .object(objectKey)
                                .stream(bais, data.length, -1)
                                .contentType("application/octet-stream")
                                .build()
                );
            }
            log.info("Successfully uploaded backup artifact to s3://{}/{}", bucket, objectKey);
        } catch (Exception e) {
            log.error("Failed to upload to S3/MinIO: bucket={}, key={}", bucket, objectKey, e);
            throw new RuntimeException("S3 upload failed", e);
        }
    }

    @Override
    public byte[] downloadBackupArtifact(String bucket, String objectKey) {
        try (InputStream stream = minioClient.getObject(
                GetObjectArgs.builder().bucket(bucket).object(objectKey).build())) {
            return stream.readAllBytes();
        } catch (Exception e) {
            log.error("Failed to download from S3/MinIO: bucket={}, key={}", bucket, objectKey, e);
            throw new RuntimeException("S3 download failed", e);
        }
    }

    @Override
    public boolean artifactExists(String bucket, String objectKey) {
        try {
            minioClient.statObject(StatObjectArgs.builder().bucket(bucket).object(objectKey).build());
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
