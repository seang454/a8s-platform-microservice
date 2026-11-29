package co.istad.billing.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.billing.domain.command.CreateBillingAccountCommand;
import co.istad.billing.domain.command.UpgradeSubscriptionPlanCommand;
import co.istad.billing.domain.event.BillingAccountCreatedEvent;
import co.istad.billing.domain.event.SubscriptionPlanUpgradedEvent;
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
public class BillingAccountAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID workspaceId;
    private UUID userUuid;
    private String stripeCustomerId;
    private String stripeSubscriptionId;
    private String tierName;
    private String status;
    private String currency;
    private long balanceCents;
    private Instant createdAt;
    private Instant updatedAt;

    @CommandHandler
    public BillingAccountAggregate(CreateBillingAccountCommand command) {
        log.info("Handling CreateBillingAccountCommand for account ID: {}", command.accountId());
        Objects.requireNonNull(command.workspaceId(), "Workspace ID required");
        Objects.requireNonNull(command.userUuid(), "User UUID required");

        UUID accId = command.accountId() != null ? command.accountId() : UUID.randomUUID();

        BillingAccountCreatedEvent event = BillingAccountCreatedEvent.builder()
                .accountId(accId)
                .workspaceId(command.workspaceId())
                .userUuid(command.userUuid())
                .tierName(command.tierName() != null ? command.tierName() : "FREE")
                .status("ACTIVE")
                .currency("USD")
                .balanceCents(0L)
                .createdAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(UpgradeSubscriptionPlanCommand command) {
        log.info("Handling UpgradeSubscriptionPlanCommand for account ID: {}", command.accountId());
        Objects.requireNonNull(command.newTierName(), "New tier name required");

        SubscriptionPlanUpgradedEvent event = SubscriptionPlanUpgradedEvent.builder()
                .accountId(this.id)
                .newTierName(command.newTierName())
                .stripeSubscriptionId(command.stripeSubscriptionId())
                .updatedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(BillingAccountCreatedEvent event) {
        this.id = event.accountId();
        this.workspaceId = event.workspaceId();
        this.userUuid = event.userUuid();
        this.tierName = event.tierName();
        this.status = event.status();
        this.currency = event.currency();
        this.balanceCents = event.balanceCents();
        this.createdAt = event.createdAt();
        this.updatedAt = event.createdAt();
    }

    @EventSourcingHandler
    public void on(SubscriptionPlanUpgradedEvent event) {
        this.tierName = event.newTierName();
        if (event.stripeSubscriptionId() != null) {
            this.stripeSubscriptionId = event.stripeSubscriptionId();
        }
        this.updatedAt = event.updatedAt();
    }

    public static BillingAccountAggregate createFreeAccount(UUID workspaceId, UUID userUuid) {
        BillingAccountAggregate acc = new BillingAccountAggregate();
        acc.setId(UUID.randomUUID());
        acc.setWorkspaceId(Objects.requireNonNull(workspaceId, "Workspace ID required"));
        acc.setUserUuid(Objects.requireNonNull(userUuid, "User UUID required"));
        acc.setTierName("FREE");
        acc.setStatus("ACTIVE");
        acc.setCurrency("USD");
        acc.setBalanceCents(0L);
        acc.setCreatedAt(Instant.now());
        acc.setUpdatedAt(Instant.now());
        return acc;
    }
}
