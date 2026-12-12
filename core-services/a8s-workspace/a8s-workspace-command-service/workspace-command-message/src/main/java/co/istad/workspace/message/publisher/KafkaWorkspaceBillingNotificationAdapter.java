package co.istad.workspace.message.publisher;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.workspace.service.port.output.WorkspaceBillingNotificationPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaWorkspaceBillingNotificationAdapter implements WorkspaceBillingNotificationPort {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public void publishBillingAlert(
            UUID workspaceId,
            UUID userUuid,
            String workspaceName,
            String planTier,
            String stage,
            String message,
            Instant periodEnd
    ) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("workspaceId", workspaceId.toString());
            if (userUuid != null) payload.put("userUuid", userUuid.toString());
            payload.put("workspaceName", workspaceName != null ? workspaceName : "A8S Workspace");
            payload.put("planTier", planTier != null ? planTier : "FREE");
            payload.put("stage", stage);
            payload.put("message", message);
            if (periodEnd != null) payload.put("periodEnd", periodEnd.toString());

            A8sEvent<Map<String, Object>> event = new A8sEvent<>("WORKSPACE_BILLING_ALERT", workspaceId, payload);
            kafkaTemplate.send(A8sKafkaTopics.WORKSPACE_EVENTS, workspaceId.toString(), event);
            log.info("Published WORKSPACE_BILLING_ALERT (stage={}) to {} for workspace {}",
                    stage, A8sKafkaTopics.WORKSPACE_EVENTS, workspaceId);
        } catch (Exception ex) {
            log.warn("Failed to publish WORKSPACE_BILLING_ALERT for workspace {}: {}", workspaceId, ex.getMessage());
        }
    }
}
