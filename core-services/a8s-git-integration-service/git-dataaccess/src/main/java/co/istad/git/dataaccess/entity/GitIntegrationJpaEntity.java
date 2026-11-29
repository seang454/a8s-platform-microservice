package co.istad.git.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "git_integrations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GitIntegrationJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "user_uuid", nullable = false)
    private UUID userUuid;

    @Column(name = "provider", nullable = false, length = 50)
    private String provider;

    @Column(name = "repository_url", nullable = false, length = 255)
    private String repositoryUrl;

    @Column(name = "default_branch", length = 100)
    private String defaultBranch;

    @Column(name = "webhook_secret", length = 255)
    private String webhookSecret;

    @Column(name = "access_token_encrypted", columnDefinition = "TEXT")
    private String accessTokenEncrypted;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
