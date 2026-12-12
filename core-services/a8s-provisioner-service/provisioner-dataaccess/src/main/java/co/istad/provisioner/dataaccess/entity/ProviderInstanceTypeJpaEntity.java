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
@Table(name = "provider_instance_types")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProviderInstanceTypeJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "provider_id", nullable = false)
    private UUID providerId;

    @Column(name = "instance_type", nullable = false, length = 80)
    private String instanceType;

    @Column(name = "vcpu", nullable = false)
    private int vcpu;

    @Column(name = "memory_gb", nullable = false)
    private int memoryGb;

    @Column(name = "tier_type", nullable = false, length = 32)
    private String tierType;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
