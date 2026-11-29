package co.istad.notification.service.port.input;

import java.util.UUID;

public interface MarkNotificationReadUseCase {
    void markAsRead(UUID id);
}
