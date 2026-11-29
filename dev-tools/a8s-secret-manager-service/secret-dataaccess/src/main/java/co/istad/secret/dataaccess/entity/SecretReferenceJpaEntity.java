package co.istad.secret.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "secret_references", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"workspace_id", "secret_key"})
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecretReferenceJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "secret_key", nullable = false, length = 100)
    private String secretKey;

    @Column(name = "vault_path", nullable = false, length = 255)
    private String vaultPath;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
