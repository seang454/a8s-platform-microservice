package co.istad.dns.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dns_records")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DnsRecordJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "cluster_id", nullable = false)
    private UUID clusterId;

    @Column(name = "hostname", nullable = false, unique = true, length = 255)
    private String hostname;

    @Column(name = "record_type", nullable = false, length = 10)
    private String recordType;

    @Column(name = "target_value", nullable = false, length = 255)
    private String targetValue;

    @Column(name = "ttl", nullable = false)
    private int ttl;

    @Column(name = "proxied", nullable = false)
    private boolean proxied;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
