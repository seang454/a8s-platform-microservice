package co.istad.billing.message.handler;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.billing.service.port.input.CreateBillingAccountUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class WorkspaceCreatedBillingListener {

    private final CreateBillingAccountUseCase createBillingAccountUseCase;

    @KafkaListener(topics = A8sKafkaTopics.WORKSPACE_EVENTS, groupId = "billing-service-workspace-group")
    public void onWorkspaceEvent(A8sEvent<?> event) {
        log.info("Billing service received workspace event: {} ID: {}", event.getEventType(), event.getEventId());
        if ("WORKSPACE_CREATED".equals(event.getEventType()) && event.getPayload() instanceof Map<?, ?> map) {
            try {
                Object ownerObj = map.get("ownerUserUuid");
                UUID workspaceId = event.getAggregateId();
                UUID ownerUserUuid = ownerObj != null ? UUID.fromString(ownerObj.toString()) : UUID.randomUUID();
                createBillingAccountUseCase.createBillingAccount(new CreateBillingAccountUseCase.CreateBillingAccountCommand(workspaceId, ownerUserUuid));
                log.info("Successfully auto-created free billing account for workspace: {}", workspaceId);
            } catch (Exception e) {
                log.error("Failed to provision billing account for workspace event: {}", event.getEventId(), e);
            }
        }
    }
}
