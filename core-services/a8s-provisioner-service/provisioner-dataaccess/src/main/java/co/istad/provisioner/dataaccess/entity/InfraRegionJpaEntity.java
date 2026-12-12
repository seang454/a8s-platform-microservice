package co.istad.provisioner.dataaccess.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "infra_regions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfraRegionJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "provider_id", nullable = false)
    private UUID providerId;

    @Column(name = "code", nullable = false, length = 64)
    private String code;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "country_code", nullable = false, length = 8)
    private String countryCode;

    @Column(name = "metro_group", length = 64)
    private String metroGroup;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "zones", columnDefinition = "jsonb")
    private List<String> zones;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "region_config", columnDefinition = "jsonb")
    private Map<String, Object> regionConfig;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
