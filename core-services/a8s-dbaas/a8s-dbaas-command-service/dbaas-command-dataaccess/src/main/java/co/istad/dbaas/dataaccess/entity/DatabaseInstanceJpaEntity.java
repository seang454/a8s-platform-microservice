package co.istad.dbaas.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "database_instances")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatabaseInstanceJpaEntity {

    @Id
    private UUID id;

    @Column(name = "cluster_id", nullable = false)
    private UUID clusterId;

    @Column(name = "engine", nullable = false, length = 50)
    private String engine;

    @Column(name = "database_version", length = 64)
    private String databaseVersion;

    @Column(name = "database_name", length = 120)
    private String databaseName;

    @Column(name = "database_username", length = 120)
    private String databaseUsername;

    @Column(name = "storage_size", length = 50)
    private String storageSize;

    @Column(name = "storage_class", length = 100)
    private String storageClass;

    @Column(name = "port")
    private Integer port;

    @Column(name = "external_access_enabled")
    private boolean externalAccessEnabled;

    @Column(name = "tls_enabled")
    private boolean tlsEnabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
