package co.istad.notification.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "notification_preferences")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationPreferenceJpaEntity {

    @Id
    private UUID id;

    @Column(name = "user_uuid", nullable = false, unique = true)
    private UUID userUuid;

    @Column(name = "build_failures", nullable = false)
    private boolean buildFailures;

    @Column(name = "rollout_ready", nullable = false)
    private boolean rolloutReady;

    @Column(name = "vulnerability_findings", nullable = false)
    private boolean vulnerabilityFindings;

    @Column(name = "weekly_digest", nullable = false)
    private boolean weeklyDigest;
}
