package co.istad.orchestrator.service.port.output;

public interface ArgoCdGitOpsDeploymentPort {

    /**
     * Deploys or synchronizes an application on a target Kubernetes cluster managed by Argo CD.
     *
     * @param applicationName       the unique name of the Argo CD application
     * @param targetClusterEndpoint the Kubernetes API server endpoint of the target cluster
     * @param namespace              the target namespace in the destination cluster
     * @param gitRepoUrl             the Git repository URL containing manifests/helm charts
     * @param targetRevision         the Git revision (branch, tag, or commit hash)
     * @param path                   the path inside the repo
     */
    void deployOrSyncApplication(
            String applicationName,
            String targetClusterEndpoint,
            String namespace,
            String gitRepoUrl,
            String targetRevision,
            String path
    );
}
