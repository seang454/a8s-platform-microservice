package co.istad.provisioner.domain.model;

import co.istad.provisioner.domain.enums.NodeTierType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProviderInstanceType {
    private UUID id;
    private UUID providerId;
    private String instanceType;
    private int vcpu;
    private int memoryGb;
    private NodeTierType tierType;
    private Instant createdAt;
}
