package co.istad.notification.service;

import co.istad.notification.domain.aggregate.NotificationAggregate;
import co.istad.notification.domain.valueobject.Recipient;
import co.istad.notification.service.port.input.GetNotificationUseCase;
import co.istad.notification.service.port.input.MarkNotificationReadUseCase;
import co.istad.notification.service.port.input.SendNotificationUseCase;
import co.istad.notification.service.port.output.EmailNotificationPort;
import co.istad.notification.service.port.output.NotificationRepositoryPort;
import co.istad.notification.service.port.output.NotificationWebSocketPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationApplicationServiceImpl implements SendNotificationUseCase, GetNotificationUseCase, MarkNotificationReadUseCase {

    private final NotificationRepositoryPort repositoryPort;
    private final ObjectProvider<NotificationWebSocketPort> webSocketPortProvider;
    private final ObjectProvider<EmailNotificationPort> emailNotificationPortProvider;

    @Override
    public NotificationAggregate sendNotification(SendNotificationCommand command) {
        Recipient recipient = new Recipient(
                command.recipientUserUuid(),
                command.recipientEmail(),
                command.recipientPhone()
        );
        NotificationAggregate notification = NotificationAggregate.createNew(
                recipient,
                command.title(),
                command.body(),
                command.tone(),
                command.type(),
                command.dataJson()
        );
        NotificationAggregate saved = repositoryPort.save(notification);
        NotificationWebSocketPort wsPort = webSocketPortProvider.getIfAvailable();
        if (wsPort != null && command.recipientUserUuid() != null) {
            wsPort.pushToUser(command.recipientUserUuid(), saved);
        }
        EmailNotificationPort emailPort = emailNotificationPortProvider.getIfAvailable();
        if (emailPort != null && command.recipientEmail() != null && !command.recipientEmail().isBlank()) {
            try {
                emailPort.sendEmail(command.recipientEmail(), command.title(), command.body());
            } catch (Exception ex) {
                log.warn("Best-effort email dispatch failed for {}: {}", command.recipientEmail(), ex.getMessage());
            }
        }
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<NotificationAggregate> getNotificationById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationAggregate> getNotificationsByUserUuid(UUID userUuid) {
        return repositoryPort.findByUserUuid(userUuid);
    }

    @Override
    public void markAsRead(UUID id) {
        repositoryPort.findById(id).ifPresent(n -> {
            n.markAsRead();
            repositoryPort.save(n);
        });
    }
}
