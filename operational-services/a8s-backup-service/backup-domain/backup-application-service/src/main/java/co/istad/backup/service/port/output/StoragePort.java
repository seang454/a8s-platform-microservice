package co.istad.backup.service.port.output;

public interface StoragePort {
    void uploadBackupArtifact(String bucket, String objectKey, byte[] data);
    byte[] downloadBackupArtifact(String bucket, String objectKey);
    boolean artifactExists(String bucket, String objectKey);
}
