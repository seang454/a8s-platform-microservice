package co.istad.backup.message.handler;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.backup.domain.enums.BackupType;
import co.istad.backup.service.port.input.InitiateBackupUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class DatabaseDeploymentBackupListener {

    private final InitiateBackupUseCase initiateBackupUseCase;

    @KafkaListener(topics = A8sKafkaTopics.DBAAS_EVENTS, groupId = "backup-service-dbaas-group")
    public void onDatabaseEvent(A8sEvent<?> event) {
        log.info("Backup service received DBaaS event: {}", event.getEventType());
        if ("DATABASE_DEPLOYED".equals(event.getEventType())) {
            try {
                UUID databaseId = event.getAggregateId();
                InitiateBackupUseCase.InitiateBackupCommand cmd = new InitiateBackupUseCase.InitiateBackupCommand(
                        databaseId,
                        UUID.randomUUID(), // workspace ID
                        "initial-snapshot-" + databaseId,
                        BackupType.SNAPSHOT
                );
                initiateBackupUseCase.initiateBackup(cmd);
                log.info("Auto-initiated initial snapshot backup for newly deployed database: {}", databaseId);
            } catch (Exception e) {
                log.error("Failed to initiate backup for DBaaS event: {}", event.getEventId(), e);
            }
        }
    }
}
