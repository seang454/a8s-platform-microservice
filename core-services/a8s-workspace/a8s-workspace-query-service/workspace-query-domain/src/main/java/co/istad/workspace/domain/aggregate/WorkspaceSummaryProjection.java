package co.istad.workspace.domain.aggregate;

import co.istad.a8scommoncore.domain.BaseEntity;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class WorkspaceSummaryProjection extends BaseEntity<UUID> {

    private UUID userUuid;
    private String name;
    private String namespace;
    private String planTier;
    private String subscriptionStatus;
    private int activeProjectsCount;
    private Instant createdAt;
}
