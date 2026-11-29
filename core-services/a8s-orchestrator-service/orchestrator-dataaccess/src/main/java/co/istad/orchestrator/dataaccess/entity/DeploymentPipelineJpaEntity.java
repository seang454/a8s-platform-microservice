package co.istad.orchestrator.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "deployment_pipelines")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentPipelineJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "cluster_id", nullable = false)
    private UUID clusterId;

    @Column(name = "pipeline_name", nullable = false, length = 100)
    private String pipelineName;

    @Column(name = "git_commit_hash", length = 100)
    private String gitCommitHash;

    @Column(name = "container_image_tag", length = 255)
    private String containerImageTag;

    @Column(name = "current_stage", length = 50)
    private String currentStage;

    @Column(name = "status", nullable = false, length = 50)
    private String status;

    @Column(name = "argo_app_sync_status", length = 50)
    private String argoAppSyncStatus;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
