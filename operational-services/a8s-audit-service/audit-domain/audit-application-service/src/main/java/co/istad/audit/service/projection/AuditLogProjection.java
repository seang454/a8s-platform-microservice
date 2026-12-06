package co.istad.audit.service.projection;

import co.istad.audit.domain.aggregate.AuditLogAggregate;
import co.istad.audit.domain.event.AuditLogRecordedEvent;
import co.istad.audit.service.port.output.AuditLogRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class AuditLogProjection {

    private final AuditLogRepositoryPort repositoryPort;

    @EventHandler
    public void on(AuditLogRecordedEvent event) {
        log.info("Projecting AuditLogRecordedEvent for auditId={}", event.auditId());
        AuditLogAggregate doc = AuditLogAggregate.builder()
                .id(event.auditId())
                .userUuid(event.userUuid())
                .userEmail(event.userEmail())
                .workspaceId(event.workspaceId())
                .action(event.action())
                .resourceType(event.resourceType())
                .resourceId(event.resourceId())
                .clientIp(event.clientIp())
                .userAgent(event.userAgent())
                .detailsJson(event.detailsJson())
                .success(event.success())
                .timestamp(event.timestamp())
                .build();
        repositoryPort.save(doc);
    }
}
