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
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "infra_providers")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfraProviderJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "code", nullable = false, unique = true, length = 64)
    private String code;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "provider_kind", nullable = false, length = 24)
    private String providerKind;

    @Column(name = "driver_type", nullable = false, length = 24)
    private String driverType;

    @Column(name = "module_path", length = 255)
    private String modulePath;

    @Column(name = "credentials_secret_ref", length = 255)
    private String credentialsSecretRef;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "provider_config", columnDefinition = "jsonb")
    private Map<String, Object> providerConfig;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
