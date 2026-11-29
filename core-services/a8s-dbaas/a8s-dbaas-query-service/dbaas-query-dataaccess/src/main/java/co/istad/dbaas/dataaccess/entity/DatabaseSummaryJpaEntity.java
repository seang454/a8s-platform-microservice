package co.istad.dbaas.dataaccess.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "database_summaries")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatabaseSummaryJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "engine")
    private String engine;

    @Column(name = "version")
    private String version;

    @Column(name = "topology")
    private String topology;

    @Column(name = "status")
    private String status;

    @Column(name = "host")
    private String host;

    @Column(name = "port")
    private int port;
}
