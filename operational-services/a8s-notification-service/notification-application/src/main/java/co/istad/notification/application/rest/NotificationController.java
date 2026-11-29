package co.istad.notification.application.rest;

import co.istad.notification.application.dto.NotificationResponse;
import co.istad.notification.application.dto.SendNotificationRequest;
import co.istad.notification.domain.aggregate.NotificationAggregate;
import co.istad.notification.service.port.input.GetNotificationUseCase;
import co.istad.notification.service.port.input.MarkNotificationReadUseCase;
import co.istad.notification.service.port.input.SendNotificationUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final SendNotificationUseCase sendNotificationUseCase;
    private final GetNotificationUseCase getNotificationUseCase;
    private final MarkNotificationReadUseCase markNotificationReadUseCase;

    @PostMapping
    public ResponseEntity<NotificationResponse> sendNotification(@Valid @RequestBody SendNotificationRequest request) {
        SendNotificationUseCase.SendNotificationCommand cmd = new SendNotificationUseCase.SendNotificationCommand(
                request.recipientUserUuid(),
                request.recipientEmail(),
                request.recipientPhone(),
                request.title(),
                request.body(),
                request.tone(),
                request.type(),
                request.dataJson()
        );
        NotificationAggregate sent = sendNotificationUseCase.sendNotification(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(NotificationResponse.fromDomain(sent));
    }

    @GetMapping("/{id}")
    public ResponseEntity<NotificationResponse> getNotification(@PathVariable UUID id) {
        return getNotificationUseCase.getNotificationById(id)
                .map(NotificationResponse::fromDomain)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{userUuid}")
    public ResponseEntity<List<NotificationResponse>> getByUserUuid(@PathVariable UUID userUuid) {
        List<NotificationResponse> list = getNotificationUseCase.getNotificationsByUserUuid(userUuid)
                .stream()
                .map(NotificationResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<Void> markAsRead(@PathVariable UUID id) {
        markNotificationReadUseCase.markAsRead(id);
        return ResponseEntity.noContent().build();
    }
}
