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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cluster_node_plans")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClusterNodePlanJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "provider_id", nullable = false)
    private UUID providerId;

    @Column(name = "plan_code", nullable = false, unique = true, length = 64)
    private String planCode;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "tier_type", nullable = false, length = 24)
    private String tierType;

    @Column(name = "vcpu", nullable = false)
    private int vcpu;

    @Column(name = "memory_gb", nullable = false)
    private int memoryGb;

    @Column(name = "disk_gb", nullable = false)
    private int diskGb;

    @Column(name = "provider_instance_type", nullable = false, length = 80)
    private String providerInstanceType;

    @Column(name = "cost_monthly_usd", nullable = false, precision = 10, scale = 2)
    private BigDecimal costMonthlyUsd;

    @Column(name = "price_monthly_usd", nullable = false, precision = 10, scale = 2)
    private BigDecimal priceMonthlyUsd;

    @Column(name = "price_hourly_usd", nullable = false, precision = 10, scale = 4)
    private BigDecimal priceHourlyUsd;

    @Column(name = "ha_fee_monthly_usd", nullable = false, precision = 10, scale = 2)
    private BigDecimal haFeeMonthlyUsd;

    @Column(name = "ha_fee_hourly_usd", nullable = false, precision = 10, scale = 4)
    private BigDecimal haFeeHourlyUsd;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
