package co.istad.orchestrator.domain.enums;

public enum PipelineStage {
    CLONE,
    BUILD,
    TEST,
    SECURITY_SCAN,
    HELM_PACKAGE,
    ARGOCD_SYNC,
    HEALTH_CHECK
}
