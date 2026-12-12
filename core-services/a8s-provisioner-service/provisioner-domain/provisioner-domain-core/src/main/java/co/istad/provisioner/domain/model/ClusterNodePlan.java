package co.istad.provisioner.domain.model;

import co.istad.provisioner.domain.enums.NodeTierType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClusterNodePlan {
    private UUID id;
    private UUID providerId;
    private String planCode;
    private String displayName;
    private NodeTierType tierType;
    private int vcpu;
    private int memoryGb;
    private int diskGb;
    private String providerInstanceType;
    private BigDecimal costMonthlyUsd;
    private BigDecimal priceMonthlyUsd;
    private BigDecimal priceHourlyUsd;
    private BigDecimal haFeeMonthlyUsd;
    private BigDecimal haFeeHourlyUsd;
    private boolean enabled;
    private Instant createdAt;
}
