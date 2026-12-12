package co.istad.provisioner.domain.model;

import java.util.List;
import java.util.Map;

public record ProvisioningExecutionResult(
        boolean success,
        String tfStateWorkspace,
        List<Map<String, Object>> provisionedNodes,
        String outputLogs,
        String errorMessage
) {}
