package co.istad.provisioner.dataaccess.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "provisioned_clusters")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProvisionedClusterJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "cluster_id", nullable = false, unique = true)
    private UUID clusterId;

    @Column(name = "order_id")
    private UUID orderId;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "provider_id", nullable = false)
    private UUID providerId;

    @Column(name = "region_id", nullable = false)
    private UUID regionId;

    @Column(name = "node_plan_id", nullable = false)
    private UUID nodePlanId;

    @Column(name = "cluster_name", nullable = false, length = 120)
    private String clusterName;

    @Column(name = "k8s_version", nullable = false, length = 48)
    private String k8sVersion;

    @Column(name = "topology_mode", length = 16)
    private String topologyMode;

    @Column(name = "cluster_engine", length = 16)
    private String clusterEngine;

    @Column(name = "security_profile", length = 32)
    private String securityProfile;

    @Column(name = "provision_mode", nullable = false, length = 32)
    private String provisionMode;

    @Column(name = "owner_type", length = 24)
    private String ownerType;

    @Column(name = "encrypted_ssh_private_key", columnDefinition = "text")
    private String encryptedSshPrivateKey;

    @Column(name = "node_count", nullable = false)
    private int nodeCount;

    @Column(name = "high_availability", nullable = false)
    private boolean highAvailability;

    @Column(name = "billing_cycle", nullable = false, length = 16)
    private String billingCycle;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "tf_state_workspace", length = 128)
    private String tfStateWorkspace;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "provisioned_nodes", columnDefinition = "jsonb")
    private List<Map<String, Object>> provisionedNodes;

    @Column(name = "last_billed_at")
    private Instant lastBilledAt;

    @Column(name = "billing_status", length = 32)
    private String billingStatus;

    @Column(name = "paid_until")
    private Instant paidUntil;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "archive_snapshot_ref", length = 255)
    private String archiveSnapshotRef;

    @Column(name = "last_notified_stage", length = 64)
    private String lastNotifiedStage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "destroyed_at")
    private Instant destroyedAt;
}
