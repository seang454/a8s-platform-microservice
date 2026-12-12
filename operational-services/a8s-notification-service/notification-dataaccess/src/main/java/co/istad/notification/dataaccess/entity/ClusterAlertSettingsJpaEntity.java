package co.istad.notification.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cluster_alert_settings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClusterAlertSettingsJpaEntity {

    @Id
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "cluster_id")
    private UUID clusterId;

    @Column(name = "email_enabled", nullable = false)
    private boolean emailEnabled;

    @Column(name = "recipient_emails", columnDefinition = "TEXT")
    private String recipientEmails;

    @Column(name = "alert_on_disconnect", nullable = false)
    private boolean alertOnDisconnect;

    @Column(name = "alert_on_node_unhealthy", nullable = false)
    private boolean alertOnNodeUnhealthy;

    @Column(name = "alert_on_pod_crash", nullable = false)
    private boolean alertOnPodCrash;

    @Column(name = "alert_on_metric_threshold", nullable = false)
    private boolean alertOnMetricThreshold;

    @Column(name = "alert_on_lifecycle", nullable = false)
    private boolean alertOnLifecycle;

    @Column(name = "cooldown_minutes", nullable = false)
    private int cooldownMinutes;

    @Column(name = "send_resolved_email", nullable = false)
    private boolean sendResolvedEmail;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
