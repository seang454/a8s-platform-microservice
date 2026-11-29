package co.istad.backup.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.backup.domain.command.CompleteBackupCommand;
import co.istad.backup.domain.command.InitiateBackupCommand;
import co.istad.backup.domain.enums.BackupStatus;
import co.istad.backup.domain.enums.BackupType;
import co.istad.backup.domain.event.BackupCompletedEvent;
import co.istad.backup.domain.event.BackupInitiatedEvent;
import lombok.*;
import lombok.experimental.SuperBuilder;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Aggregate
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Slf4j
public class DatabaseBackupAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID databaseId;
    private UUID workspaceId;
    private String backupName;
    private BackupType type;
    private BackupStatus status;
    private String s3Bucket;
    private String s3ObjectKey;
    private long sizeBytes;
    private Instant createdAt;
    private Instant completedAt;

    @CommandHandler
    public DatabaseBackupAggregate(InitiateBackupCommand command) {
        log.info("Handling InitiateBackupCommand for backup ID: {}", command.backupId());
        Objects.requireNonNull(command.databaseId(), "Database ID required");
        Objects.requireNonNull(command.workspaceId(), "Workspace ID required");
        Objects.requireNonNull(command.backupName(), "Backup name required");

        UUID bId = command.backupId() != null ? command.backupId() : UUID.randomUUID();

        BackupInitiatedEvent event = BackupInitiatedEvent.builder()
                .backupId(bId)
                .databaseId(command.databaseId())
                .workspaceId(command.workspaceId())
                .backupName(command.backupName())
                .type(command.type() != null ? command.type() : BackupType.SNAPSHOT)
                .status(BackupStatus.IN_PROGRESS)
                .initiatedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(CompleteBackupCommand command) {
        log.info("Handling CompleteBackupCommand for backup ID: {}", command.backupId());
        Objects.requireNonNull(command.s3Bucket(), "S3 bucket required");
        Objects.requireNonNull(command.s3ObjectKey(), "S3 object key required");

        BackupCompletedEvent event = BackupCompletedEvent.builder()
                .backupId(this.id)
                .s3Bucket(command.s3Bucket())
                .s3ObjectKey(command.s3ObjectKey())
                .sizeBytes(command.sizeBytes())
                .status(BackupStatus.COMPLETED)
                .completedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(BackupInitiatedEvent event) {
        this.id = event.backupId();
        this.databaseId = event.databaseId();
        this.workspaceId = event.workspaceId();
        this.backupName = event.backupName();
        this.type = event.type();
        this.status = event.status();
        this.createdAt = event.initiatedAt();
    }

    @EventSourcingHandler
    public void on(BackupCompletedEvent event) {
        this.s3Bucket = event.s3Bucket();
        this.s3ObjectKey = event.s3ObjectKey();
        this.sizeBytes = event.sizeBytes();
        this.status = event.status();
        this.completedAt = event.completedAt();
    }

    public static DatabaseBackupAggregate initiateBackup(UUID databaseId, UUID workspaceId, String name, BackupType type) {
        DatabaseBackupAggregate backup = new DatabaseBackupAggregate();
        backup.setId(UUID.randomUUID());
        backup.setDatabaseId(Objects.requireNonNull(databaseId, "Database ID required"));
        backup.setWorkspaceId(Objects.requireNonNull(workspaceId, "Workspace ID required"));
        backup.setBackupName(Objects.requireNonNull(name, "Backup name required"));
        backup.setType(type != null ? type : BackupType.SNAPSHOT);
        backup.setStatus(BackupStatus.IN_PROGRESS);
        backup.setCreatedAt(Instant.now());
        return backup;
    }

    public void completeBackup(String s3Bucket, String s3Key, long sizeBytes) {
        this.s3Bucket = s3Bucket;
        this.s3ObjectKey = s3Key;
        this.sizeBytes = sizeBytes;
        this.status = BackupStatus.COMPLETED;
        this.completedAt = Instant.now();
    }
}
