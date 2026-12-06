package co.istad.workspace.message.publisher;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.workspace.service.port.output.WorkspaceInviteNotificationPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Hexagonal Outbound Adapter: publishes WORKSPACE_MEMBER_INVITED events to Kafka
 * so a8s-notification-service sends the invitation email asynchronously.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaWorkspaceInviteNotificationAdapter implements WorkspaceInviteNotificationPort {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public boolean sendInvitationEmail(
            String toEmail,
            String workspaceName,
            String invitedBy,
            String role,
            String inviteLink
    ) {
        if (toEmail == null || toEmail.isBlank()) {
            return false;
        }
        try {
            String normalizedEmail = toEmail.trim().toLowerCase();
            UUID eventKey = UUID.nameUUIDFromBytes(normalizedEmail.getBytes(StandardCharsets.UTF_8));

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("toEmail", normalizedEmail);
            payload.put("workspaceName", workspaceName != null ? workspaceName : "A8S Workspace");
            payload.put("invitedBy", invitedBy != null && !invitedBy.isBlank() ? invitedBy : "A workspace owner");
            payload.put("role", role != null ? role : "DEVELOPER");
            payload.put("inviteLink", inviteLink != null ? inviteLink : "");

            A8sEvent<Map<String, Object>> event = new A8sEvent<>("WORKSPACE_MEMBER_INVITED", eventKey, payload);
            kafkaTemplate.send(A8sKafkaTopics.WORKSPACE_EVENTS, eventKey.toString(), event);
            log.info("Published WORKSPACE_MEMBER_INVITED event to Kafka topic {} for {}",
                    A8sKafkaTopics.WORKSPACE_EVENTS, normalizedEmail);
            return true;
        } catch (Exception ex) {
            log.warn("Failed to publish WORKSPACE_MEMBER_INVITED event for {}: {}", toEmail, ex.getMessage());
            return false;
        }
    }
}
