package co.istad.dbaas.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "database_resources")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatabaseResourceJpaEntity {

    @Id
    private UUID id;

    @Column(name = "deployment_id", nullable = false)
    private UUID deploymentId;

    @Column(name = "cpu_request", length = 50)
    private String cpuRequest;

    @Column(name = "mem_request", length = 50)
    private String memRequest;

    @Column(name = "cpu_limit", length = 50)
    private String cpuLimit;

    @Column(name = "mem_limit", length = 50)
    private String memLimit;

    @Column(name = "resource_profile", length = 50)
    private String resourceProfile;
}
