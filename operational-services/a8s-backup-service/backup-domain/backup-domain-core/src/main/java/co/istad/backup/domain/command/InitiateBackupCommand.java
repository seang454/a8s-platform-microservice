package co.istad.backup.domain.command;

import co.istad.backup.domain.enums.BackupType;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record InitiateBackupCommand(
        @TargetAggregateIdentifier
        UUID backupId,
        UUID databaseId,
        UUID workspaceId,
        String backupName,
        BackupType type
) {}
