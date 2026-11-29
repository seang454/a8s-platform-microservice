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
            SendNotificationUseCase.SendNotificationCommand cmd = new SendNotificationUseCase.SendNotificationCommand(
                    UUID.randomUUID(),
                    "devops@example.com",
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
}
