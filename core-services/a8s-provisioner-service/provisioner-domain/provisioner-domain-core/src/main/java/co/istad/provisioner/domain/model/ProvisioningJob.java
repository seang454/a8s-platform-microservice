package co.istad.provisioner.domain.model;

import co.istad.provisioner.domain.enums.ProvisioningAction;
import co.istad.provisioner.domain.enums.ProvisioningJobStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProvisioningJob {
    private UUID id;
    private UUID provisionedClusterId;
    private ProvisioningAction action;
    private ProvisioningJobStatus status;
    private Map<String, Object> inputVars;
    private String outputLogs;
    private String errorMessage;
    private Instant startedAt;
    private Instant finishedAt;
}
