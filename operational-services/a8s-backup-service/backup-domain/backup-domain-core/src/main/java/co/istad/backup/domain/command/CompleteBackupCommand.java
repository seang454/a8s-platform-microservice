package co.istad.backup.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record CompleteBackupCommand(
        @TargetAggregateIdentifier
        UUID backupId,
        String s3Bucket,
        String s3ObjectKey,
        long sizeBytes
) {}
