package co.istad.workspace.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "project_microservices")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectMicroserviceJpaEntity {

    @Id
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "repo_url", nullable = false, length = 255)
    private String repoUrl;

    @Column(name = "repo_full_name", nullable = false, length = 255)
    private String repoFullName;

    @Column(name = "repo_provider", length = 50)
    private String repoProvider;

    @Column(nullable = false, length = 100)
    private String branch;

    @Column(name = "app_port")
    private Integer appPort;

    @Column(name = "service_type", length = 50)
    private String serviceType;

    @Column(length = 100)
    private String framework;

    @Column(name = "expose_public")
    private boolean exposePublic;

    @Column(name = "custom_domain", length = 255)
    private String customDomain;

    @Column(name = "canvas_position_x")
    private Double canvasPositionX;

    @Column(name = "canvas_position_y")
    private Double canvasPositionY;

    @Column(name = "env_json", columnDefinition = "text")
    private String envJson;

    @Column(name = "relationships_json", columnDefinition = "text")
    private String relationshipsJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
