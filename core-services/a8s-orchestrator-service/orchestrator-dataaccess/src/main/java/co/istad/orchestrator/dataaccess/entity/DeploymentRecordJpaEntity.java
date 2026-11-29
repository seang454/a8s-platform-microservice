package co.istad.orchestrator.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "deployment_records")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentRecordJpaEntity {

    @Id
    private UUID id;

    @Column(name = "pipeline_id", nullable = false)
    private UUID pipelineId;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "release_tag", length = 100)
    private String releaseTag;

    @Column(name = "commit_hash", length = 100)
    private String commitHash;

    @Column(length = 50)
    private String status;

    @Column(name = "log_output", columnDefinition = "text")
    private String logOutput;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
