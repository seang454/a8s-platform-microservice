package co.istad.security.message.handler;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.security.domain.enums.ScannerType;
import co.istad.security.service.port.input.TriggerSecurityScanUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class PipelineDeploymentSecurityListener {

    private final TriggerSecurityScanUseCase triggerSecurityScanUseCase;

    @KafkaListener(topics = A8sKafkaTopics.ORCHESTRATOR_EVENTS, groupId = "security-scanner-pipeline-group")
    public void onPipelineEvent(A8sEvent<?> event) {
        log.info("Security scanner received orchestrator event: {}", event.getEventType());
        if ("PIPELINE_COMPLETED".equals(event.getEventType()) || "PIPELINE_TRIGGERED".equals(event.getEventType())) {
            try {
                UUID projectId = event.getAggregateId() != null ? event.getAggregateId() : UUID.randomUUID();
                TriggerSecurityScanUseCase.TriggerScanCommand cmd = new TriggerSecurityScanUseCase.TriggerScanCommand(
                        projectId,
                        "registry.a8s.internal/apps/pipeline-" + projectId + ":latest",
                        ScannerType.TRIVY
                );
                triggerSecurityScanUseCase.triggerScan(cmd);
                log.info("Auto-triggered Trivy security scan for pipeline project: {}", projectId);
            } catch (Exception e) {
                log.error("Failed to trigger security scan for event: {}", event.getEventId(), e);
            }
        }
    }
}
