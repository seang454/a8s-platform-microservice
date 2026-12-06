package co.istad.billing.service.projection;

import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import co.istad.billing.domain.event.BillingAccountCreatedEvent;
import co.istad.billing.domain.event.SubscriptionPlanUpgradedEvent;
import co.istad.billing.service.port.output.BillingAccountRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class BillingAccountProjection {

    private final BillingAccountRepositoryPort repositoryPort;

    @EventHandler
    public void on(BillingAccountCreatedEvent event) {
        log.info("Projecting BillingAccountCreatedEvent for accountId={}", event.accountId());
        BillingAccountAggregate entity = BillingAccountAggregate.builder()
                .id(event.accountId())
                .workspaceId(event.workspaceId())
                .userUuid(event.userUuid())
                .tierName(event.tierName())
                .status(event.status())
                .currency(event.currency())
                .balanceCents(event.balanceCents())
                .createdAt(event.createdAt())
                .updatedAt(event.createdAt())
                .build();
        repositoryPort.save(entity);
    }

    @EventHandler
    public void on(SubscriptionPlanUpgradedEvent event) {
        log.info("Projecting SubscriptionPlanUpgradedEvent for accountId={}", event.accountId());
        repositoryPort.findById(event.accountId()).ifPresent(account -> {
            account.setTierName(event.newTierName());
            if (event.stripeSubscriptionId() != null) {
                account.setStripeSubscriptionId(event.stripeSubscriptionId());
            }
            account.setUpdatedAt(event.updatedAt());
            repositoryPort.save(account);
        });
    }
}
