package co.istad.dbaas.domain.enums;

public enum DatabaseStatus {
    PROVISIONING,
    RUNNING,
    STOPPED,
    BACKING_UP,
    RESTORING,
    FAILED,
    TERMINATED
}
