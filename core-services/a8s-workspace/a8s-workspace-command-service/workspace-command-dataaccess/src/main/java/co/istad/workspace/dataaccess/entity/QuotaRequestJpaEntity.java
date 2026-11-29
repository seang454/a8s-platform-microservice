package co.istad.workspace.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "quota_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuotaRequestJpaEntity {

    @Id
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "user_uuid", nullable = false)
    private UUID userUuid;

    @Column(name = "requested_cpu", nullable = false, length = 32)
    private String requestedCpu;

    @Column(name = "requested_memory", nullable = false, length = 32)
    private String requestedMemory;

    @Column(name = "requested_storage", nullable = false, length = 32)
    private String requestedStorage;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "payment_amount")
    private Double paymentAmount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
