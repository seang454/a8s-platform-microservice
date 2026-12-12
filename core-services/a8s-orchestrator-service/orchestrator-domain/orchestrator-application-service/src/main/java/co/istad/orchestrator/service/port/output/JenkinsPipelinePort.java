package co.istad.orchestrator.service.port.output;

public interface JenkinsPipelinePort {

    record MicroservicesBuildRequest(
            String userId,
            String workspaceId,
            String projectName,
            String platformDomain,
            String gitopsBranch,
            String targetCluster,
            String servicesJson,
            String changedServices,
            boolean enableSonarQubeScan,
            boolean uploadDefectDojo
    ) {}

    record JenkinsTriggerResult(
            boolean triggered,
            String jobName,
            String queueUrl,
            Integer queueItemId,
            String message
    ) {}

    record JenkinsLogChunk(
            Integer buildNumber,
            String text,
            long nextOffset,
            boolean moreData,
            boolean queued,
            String result
    ) {}

    JenkinsTriggerResult triggerMicroservicesBuild(MicroservicesBuildRequest request);

    JenkinsLogChunk fetchProgressiveLogs(String jobName, Integer queueItemId, Integer buildNumber, long startOffset);
}
