package co.istad.notification.message.handler;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.notification.domain.enums.NotificationTone;
import co.istad.notification.domain.enums.NotificationType;
import co.istad.notification.service.port.input.SendNotificationUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class PlatformNotificationKafkaListener {

    private final SendNotificationUseCase sendNotificationUseCase;

    @KafkaListener(
            topics = {
                    A8sKafkaTopics.WORKSPACE_EVENTS,
                    A8sKafkaTopics.CLUSTER_EVENTS,
                    A8sKafkaTopics.DBAAS_EVENTS,
                    A8sKafkaTopics.ORCHESTRATOR_EVENTS
            },
            groupId = "notification-service-platform-group"
    )
    public void onPlatformEvent(A8sEvent<?> event) {
        log.info("Notification service dispatching notice for event: {}", event.getEventType());
        try {
            if ("WORKSPACE_MEMBER_INVITED".equalsIgnoreCase(event.getEventType())
                    && event.getPayload() instanceof Map<?, ?> map) {
                handleWorkspaceMemberInvited(map);
                return;
            }

            SendNotificationUseCase.SendNotificationCommand cmd = new SendNotificationUseCase.SendNotificationCommand(
                    UUID.randomUUID(),
                    null,
                    null,
                    "Platform Notice: " + event.getEventType(),
                    "Event " + event.getEventType() + " processed for ID: " + event.getAggregateId(),
                    NotificationTone.INFO,
                    NotificationType.SYSTEM_NOTICE,
                    event.toString()
            );
            sendNotificationUseCase.sendNotification(cmd);
        } catch (Exception e) {
            log.error("Failed to send notification for event: {}", event.getEventId(), e);
        }
    }

    private void handleWorkspaceMemberInvited(Map<?, ?> payload) {
        String toEmail = stringValue(payload.get("toEmail"), "");
        if (toEmail.isBlank()) {
            log.warn("Ignoring WORKSPACE_MEMBER_INVITED event with missing toEmail");
            return;
        }
        String workspaceName = stringValue(payload.get("workspaceName"), "A8S Workspace");
        String invitedBy = stringValue(payload.get("invitedBy"), "A workspace owner");
        String role = stringValue(payload.get("role"), "DEVELOPER");
        String inviteLink = stringValue(payload.get("inviteLink"), "https://app.seang.shop/team");

        String subject = "You've been invited to join " + workspaceName + " on A8S Cloud";
        String htmlBody = """
                <div style="font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; max-width: 560px; margin: 0 auto; padding: 28px; background: #0f0f0f; color: #f8fafc; border-radius: 16px; border: 1px solid #262626;">
                  <h2 style="margin: 0 0 12px 0; color: #ffffff; font-size: 20px;">Workspace Invitation</h2>
                  <p style="margin: 0 0 16px 0; line-height: 1.6; color: #d1d5db;">
                    <strong style="color: #ffffff;">%s</strong> invited you to join
                    <strong style="color: #fb923c;">%s</strong> as a
                    <strong style="color: #ffffff;">%s</strong> on A8S Cloud Platform.
                  </p>
                  <p style="margin: 24px 0;">
                    <a href="%s" style="display: inline-block; background: linear-gradient(135deg, #f97316, #dc2626); color: #ffffff; text-decoration: none; font-weight: 700; padding: 12px 22px; border-radius: 10px;">
                      Accept Invitation
                    </a>
                  </p>
                  <p style="margin: 0 0 8px 0; font-size: 13px; color: #9ca3af;">
                    Or copy and paste this link into your browser:
                  </p>
                  <p style="margin: 0 0 16px 0; font-size: 12px; word-break: break-all; color: #fb923c;">
                    %s
                  </p>
                  <p style="margin: 0; font-size: 12px; color: #6b7280;">
                    This invitation expires in 7 days. If you don't have an A8S account yet, you can create one after opening the link.
                  </p>
                </div>
                """.formatted(
                escapeHtml(invitedBy),
                escapeHtml(workspaceName),
                escapeHtml(role),
                escapeHtml(inviteLink),
                escapeHtml(inviteLink)
        );

        UUID recipientUuid = UUID.nameUUIDFromBytes(toEmail.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
        SendNotificationUseCase.SendNotificationCommand cmd = new SendNotificationUseCase.SendNotificationCommand(
                recipientUuid,
                toEmail.trim().toLowerCase(),
                null,
                subject,
                htmlBody,
                NotificationTone.INFO,
                NotificationType.SYSTEM_NOTICE,
                "{\"inviteLink\":\"" + inviteLink + "\",\"role\":\"" + role + "\"}"
        );
        sendNotificationUseCase.sendNotification(cmd);
        log.info("Dispatched WORKSPACE_MEMBER_INVITED email notification to {}", toEmail);
    }

    private String stringValue(Object value, String fallback) {
        if (value == null) return fallback;
        String s = value.toString().trim();
        return s.isEmpty() ? fallback : s;
    }

    private String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
