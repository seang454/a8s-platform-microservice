package co.istad.provisioner.domain.enums;

public enum ProvisionedClusterStatus {
    QUEUED,
    PROVISIONING,
    RUNNING,
    SCALING,
    DESTROYING,
    DESTROYED,
    FAILED
}
