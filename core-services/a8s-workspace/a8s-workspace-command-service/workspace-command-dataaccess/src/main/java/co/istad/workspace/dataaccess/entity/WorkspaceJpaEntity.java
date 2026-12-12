package co.istad.workspace.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workspaces")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkspaceJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_uuid", nullable = false)
    private UUID userUuid;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "namespace", nullable = false, length = 100)
    private String namespace;

    @Column(name = "service_account_name", length = 100)
    private String serviceAccountName;

    @Column(name = "storage_pvc_name", length = 100)
    private String storagePvcName;

    @Column(name = "kubernetes_certificate_secret_name", length = 100)
    private String kubernetesCertificateSecretName;

    @Column(name = "kubernetes_group_name", length = 100)
    private String kubernetesGroupName;

    @Column(name = "kubernetes_user_name", length = 100)
    private String kubernetesUserName;

    @Column(name = "plan_tier", length = 32)
    private String planTier;

    @Column(name = "billing_status", length = 32)
    private String billingStatus;

    @Column(name = "current_period_start")
    private Instant currentPeriodStart;

    @Column(name = "current_period_end")
    private Instant currentPeriodEnd;

    @Column(name = "grace_period_ends_at")
    private Instant gracePeriodEndsAt;

    @Column(name = "last_notified_stage", length = 64)
    private String lastNotifiedStage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
