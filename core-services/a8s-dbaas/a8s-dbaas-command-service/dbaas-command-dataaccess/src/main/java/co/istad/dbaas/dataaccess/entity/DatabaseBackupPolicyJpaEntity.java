package co.istad.dbaas.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "database_backup_policies")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatabaseBackupPolicyJpaEntity {

    @Id
    private UUID id;

    @Column(name = "deployment_id", nullable = false)
    private UUID deploymentId;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "destination_path", length = 255)
    private String destinationPath;

    @Column(name = "retention_policy", length = 100)
    private String retentionPolicy;

    @Column(name = "schedule", length = 100)
    private String schedule;

    @Column(name = "last_backup_at")
    private Instant lastBackupAt;

    @Column(name = "last_backup_status", length = 32)
    private String lastBackupStatus;
}
