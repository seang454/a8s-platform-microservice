package co.istad.workspace.domain.event;

import co.istad.a8scommoncore.domain.DomainEvent;
import co.istad.workspace.domain.enums.SubscriptionStatus;
import co.istad.workspace.domain.enums.SubscriptionTier;
import co.istad.workspace.domain.valueobject.ResourceQuota;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record WorkspaceCreatedEvent(
        UUID workspaceId,
        UUID userUuid,
        String name,
        String namespace,
        SubscriptionTier planTier,
        SubscriptionStatus subscriptionStatus,
        ResourceQuota resourceQuota,
        Instant createdAt
) implements DomainEvent {}
