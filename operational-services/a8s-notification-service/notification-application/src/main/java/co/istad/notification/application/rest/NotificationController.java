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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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

    @GetMapping("/me")
    public ResponseEntity<List<NotificationResponse>> getMyNotifications(@AuthenticationPrincipal Jwt jwt) {
        UUID userUuid = extractUserUuid(jwt);
        if (userUuid == null) {
            return ResponseEntity.ok(List.of());
        }
        List<NotificationResponse> list = getNotificationUseCase.getNotificationsByUserUuid(userUuid)
                .stream()
                .map(NotificationResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }

    private UUID extractUserUuid(Jwt jwt) {
        if (jwt == null) {
            return null;
        }
        // 1. Try "uuid" claim (standard in a8s-platform SecurityUtil)
        String uuidClaim = jwt.getClaimAsString("uuid");
        if (uuidClaim != null && !uuidClaim.isBlank()) {
            try {
                return UUID.fromString(uuidClaim);
            } catch (IllegalArgumentException ignored) {}
        }
        // 2. Try "sub" (subject) if it is a valid UUID
        String sub = jwt.getSubject();
        if (sub != null && !sub.isBlank()) {
            try {
                return UUID.fromString(sub);
            } catch (IllegalArgumentException ignored) {}
        }
        // 3. Try standard Keycloak / OIDC user ID claim "user_id" or "sub_uuid"
        for (String claimName : List.of("user_id", "userId", "sub_uuid")) {
            String val = jwt.getClaimAsString(claimName);
            if (val != null && !val.isBlank()) {
                try {
                    return UUID.fromString(val);
                } catch (IllegalArgumentException ignored) {}
            }
        }
        // 4. Fallback: deterministic UUID derived from username string so string subjects like "seang" never crash
        if (sub != null && !sub.isBlank()) {
            return UUID.nameUUIDFromBytes(sub.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        return null;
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
