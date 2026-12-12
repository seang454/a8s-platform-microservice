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

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "infra_metros")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfraMetroJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "code", nullable = false, unique = true, length = 64)
    private String code;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "country_code", nullable = false, length = 8)
    private String countryCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
