package co.istad.audit.message.handler;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.audit.service.port.input.RecordAuditLogUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class PlatformAuditKafkaListener {

    private final RecordAuditLogUseCase recordAuditLogUseCase;

    @KafkaListener(
            topics = {
                    A8sKafkaTopics.WORKSPACE_EVENTS,
                    A8sKafkaTopics.CLUSTER_EVENTS,
                    A8sKafkaTopics.DBAAS_EVENTS,
                    A8sKafkaTopics.ORCHESTRATOR_EVENTS,
                    A8sKafkaTopics.BILLING_EVENTS
            },
            groupId = "audit-service-platform-group"
    )
    public void onPlatformEvent(A8sEvent<?> event) {
        log.info("Audit service recording event: {} for aggregate: {}", event.getEventType(), event.getAggregateId());
        try {
            RecordAuditLogUseCase.RecordAuditLogCommand cmd = new RecordAuditLogUseCase.RecordAuditLogCommand(
                    UUID.randomUUID(), // System actor or event user
                    "system@a8s.internal",
                    event.getAggregateId(),
                    event.getEventType(),
                    "KAFKA_EVENT",
                    event.getEventId(),
                    true,
                    event.toString()
            );
            recordAuditLogUseCase.recordAuditLog(cmd);
        } catch (Exception e) {
            log.error("Failed to write audit log for event: {}", event.getEventId(), e);
        }
    }
}
