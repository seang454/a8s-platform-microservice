package co.istad.notification.service;

import co.istad.notification.domain.aggregate.NotificationAggregate;
import co.istad.notification.domain.valueobject.Recipient;
import co.istad.notification.service.port.input.GetNotificationUseCase;
import co.istad.notification.service.port.input.MarkNotificationReadUseCase;
import co.istad.notification.service.port.input.SendNotificationUseCase;
import co.istad.notification.service.port.output.NotificationRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationApplicationServiceImpl implements SendNotificationUseCase, GetNotificationUseCase, MarkNotificationReadUseCase {

    private final NotificationRepositoryPort repositoryPort;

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
        return repositoryPort.save(notification);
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
