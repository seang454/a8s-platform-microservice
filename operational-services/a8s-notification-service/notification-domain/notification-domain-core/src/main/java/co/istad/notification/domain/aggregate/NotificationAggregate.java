package co.istad.notification.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.notification.domain.command.MarkNotificationAsReadCommand;
import co.istad.notification.domain.command.SendNotificationCommand;
import co.istad.notification.domain.enums.NotificationTone;
import co.istad.notification.domain.enums.NotificationType;
import co.istad.notification.domain.event.NotificationMarkedAsReadEvent;
import co.istad.notification.domain.event.NotificationSentEvent;
import co.istad.notification.domain.valueobject.Recipient;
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
public class NotificationAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private Recipient recipient;
    private String title;
    private String body;
    private NotificationTone tone;
    private NotificationType type;
    private String dataJson;
    private boolean isRead;
    private Instant createdAt;
    private Instant readAt;

    @CommandHandler
    public NotificationAggregate(SendNotificationCommand command) {
        log.info("Handling SendNotificationCommand for notification ID: {}", command.notificationId());
        Objects.requireNonNull(command.title(), "Notification title required");

        UUID nId = command.notificationId() != null ? command.notificationId() : UUID.randomUUID();

        NotificationSentEvent event = NotificationSentEvent.builder()
                .notificationId(nId)
                .recipient(command.recipient())
                .title(command.title())
                .body(command.body())
                .tone(command.tone() != null ? command.tone() : NotificationTone.INFO)
                .type(command.type() != null ? command.type() : NotificationType.SYSTEM_NOTICE)
                .dataJson(command.dataJson())
                .isRead(false)
                .createdAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(MarkNotificationAsReadCommand command) {
        log.info("Handling MarkNotificationAsReadCommand for notification ID: {}", command.notificationId());

        if (!this.isRead) {
            NotificationMarkedAsReadEvent event = NotificationMarkedAsReadEvent.builder()
                    .notificationId(this.id)
                    .readAt(Instant.now())
                    .build();

            AggregateLifecycle.apply(event);
        }
    }

    @EventSourcingHandler
    public void on(NotificationSentEvent event) {
        this.id = event.notificationId();
        this.recipient = event.recipient();
        this.title = event.title();
        this.body = event.body();
        this.tone = event.tone();
        this.type = event.type();
        this.dataJson = event.dataJson();
        this.isRead = false;
        this.createdAt = event.createdAt();
    }

    @EventSourcingHandler
    public void on(NotificationMarkedAsReadEvent event) {
        this.isRead = true;
        this.readAt = event.readAt();
    }

    public static NotificationAggregate createNew(
            Recipient recipient,
            String title,
            String body,
            NotificationTone tone,
            NotificationType type,
            String dataJson
    ) {
        NotificationAggregate notification = new NotificationAggregate();
        notification.setId(UUID.randomUUID());
        notification.setRecipient(recipient);
        notification.setTitle(title);
        notification.setBody(body);
        notification.setTone(tone != null ? tone : NotificationTone.INFO);
        notification.setType(type != null ? type : NotificationType.SYSTEM_NOTICE);
        notification.setDataJson(dataJson);
        notification.setRead(false);
        notification.setCreatedAt(Instant.now());
        return notification;
    }

    public void markAsRead() {
        if (!this.isRead) {
            this.isRead = true;
            this.readAt = Instant.now();
        }
    }
}
