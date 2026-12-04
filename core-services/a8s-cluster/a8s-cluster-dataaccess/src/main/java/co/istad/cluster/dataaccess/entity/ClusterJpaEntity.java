package co.istad.cluster.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "clusters")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClusterJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "provider", nullable = false, length = 50)
    private String provider;

    @Column(name = "status", nullable = false, length = 50)
    private String status;

    @Column(name = "environment", nullable = false, length = 50)
    private String environment;

    @Column(name = "api_server_endpoint", length = 255)
    private String apiServerEndpoint;

    @Column(name = "kubeconfig_encrypted", columnDefinition = "TEXT")
    private String kubeconfigEncrypted;

    @Column(name = "default_ingress_domain", length = 255)
    private String defaultIngressDomain;

    @Column(name = "storage_provider", length = 50)
    private String storageProvider;

    @Column(name = "connection_mode", length = 30)
    private String connectionMode;

    @Column(name = "agent_token", length = 128, unique = true)
    private String agentToken;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
