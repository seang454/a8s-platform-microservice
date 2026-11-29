package co.istad.cluster.service.dto;

import java.util.List;

public record ClusterCompatibilityReport(
        boolean canProceed,
        String overallStatus, // "COMPATIBLE" or "CONFLICT_PAUSED"
        List<ComponentInspectionResult> components,
        String recommendation
) {
    public record ComponentInspectionResult(
            String componentName,
            ComponentState state,
            String detectedVersion,
            String requiredSpec,
            String message
    ) {
    }

    public enum ComponentState {
        MISSING,
        COMPATIBLE,
        CONFLICT
    }
}
