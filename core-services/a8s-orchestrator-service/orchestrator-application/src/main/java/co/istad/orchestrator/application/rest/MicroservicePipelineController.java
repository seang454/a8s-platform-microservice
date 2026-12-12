package co.istad.orchestrator.application.rest;

import co.istad.orchestrator.domain.aggregate.DeploymentPipelineAggregate;
import co.istad.orchestrator.service.port.input.TriggerDeploymentPipelineUseCase;
import co.istad.orchestrator.service.port.output.JenkinsPipelinePort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Slf4j
public class MicroservicePipelineController {

    private final TriggerDeploymentPipelineUseCase triggerDeploymentPipelineUseCase;

    @Autowired(required = false)
    private JenkinsPipelinePort jenkinsPipelinePort;

    public record MicroservicesDeployRequest(
            UUID projectId,
            UUID clusterId,
            String userId,
            String workspaceId,
            String projectName,
            String platformDomain,
            String gitopsBranch,
            String targetCluster,
            String servicesJson,
            String changedServices,
            Boolean enableSonarQubeScan,
            Boolean uploadDefectDojo
    ) {}

    @PostMapping("/api/v1/pipelines/microservices/deploy")
    public ResponseEntity<Map<String, Object>> deployMicroservices(
            @RequestBody MicroservicesDeployRequest request
    ) {
        String resolvedTargetCluster = (request.targetCluster() != null && !request.targetCluster().isBlank())
                ? request.targetCluster().trim()
                : (request.clusterId() != null ? "cluster-" + request.clusterId() : "");

        DeploymentPipelineAggregate pipeline = triggerDeploymentPipelineUseCase.triggerPipeline(
                new TriggerDeploymentPipelineUseCase.TriggerPipelineCommand(
                        request.projectId() != null ? request.projectId() : UUID.randomUUID(),
                        request.clusterId(),
                        "deploy-microservices:" + (request.projectName() != null ? request.projectName() : "stack"),
                        request.gitopsBranch() != null && !request.gitopsBranch().isBlank() ? request.gitopsBranch() : "main"
                )
        );

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("pipelineId", pipeline.getId());
        response.put("projectId", pipeline.getProjectId());
        response.put("targetCluster", resolvedTargetCluster);
        response.put("status", pipeline.getStatus().name());

        if (jenkinsPipelinePort == null) {
            response.put("triggered", false);
            response.put("jenkinsJobName", "deploy-microservices");
            response.put("message", "Jenkins adapter bean is not configured.");
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
        }

        JenkinsPipelinePort.JenkinsTriggerResult result = jenkinsPipelinePort.triggerMicroservicesBuild(
                new JenkinsPipelinePort.MicroservicesBuildRequest(
                        request.userId(),
                        request.workspaceId(),
                        request.projectName(),
                        request.platformDomain(),
                        request.gitopsBranch(),
                        resolvedTargetCluster,
                        request.servicesJson(),
                        request.changedServices(),
                        Boolean.TRUE.equals(request.enableSonarQubeScan()),
                        request.uploadDefectDojo() == null || Boolean.TRUE.equals(request.uploadDefectDojo())
                )
        );

        response.put("triggered", result.triggered());
        response.put("jenkinsJobName", result.jobName());
        response.put("queueUrl", result.queueUrl());
        response.put("queueItemId", result.queueItemId());
        response.put("message", result.message());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping(value = "/api/v1/jenkins/logs/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamJenkinsLogs(
            @RequestParam(value = "job", required = false, defaultValue = "deploy-microservices") String job,
            @RequestParam(value = "queueItem", required = false) Integer queueItem,
            @RequestParam(value = "build", required = false) Integer build
    ) {
        SseEmitter emitter = new SseEmitter(0L);
        Thread.ofVirtual().start(() -> {
            long offset = 0L;
            Integer currentBuild = build;
            try {
                if (jenkinsPipelinePort == null) {
                    emitter.send(SseEmitter.event().name("error").data("Jenkins log streamer is not configured."));
                    emitter.complete();
                    return;
                }

                for (int tick = 0; tick < 1800; tick++) {
                    JenkinsPipelinePort.JenkinsLogChunk chunk = jenkinsPipelinePort.fetchProgressiveLogs(
                            job, queueItem, currentBuild, offset
                    );
                    if (chunk.buildNumber() != null) {
                        currentBuild = chunk.buildNumber();
                    }
                    if (chunk.text() != null && !chunk.text().isEmpty()) {
                        emitter.send(SseEmitter.event()
                                .name("log")
                                .data(Map.of(
                                        "buildNumber", currentBuild != null ? currentBuild : 0,
                                        "text", chunk.text(),
                                        "offset", chunk.nextOffset()
                                )));
                    } else if (chunk.queued() && tick % 5 == 0) {
                        emitter.send(SseEmitter.event()
                                .name("status")
                                .data(Map.of(
                                        "status", "QUEUED",
                                        "message", chunk.result() != null ? chunk.result() : "Queued in Jenkins..."
                                )));
                    }
                    offset = chunk.nextOffset();

                    if (!chunk.moreData() && !chunk.queued()) {
                        emitter.send(SseEmitter.event()
                                .name("complete")
                                .data(Map.of(
                                        "buildNumber", currentBuild != null ? currentBuild : 0,
                                        "result", chunk.result() != null ? chunk.result() : "SUCCESS"
                                )));
                        emitter.complete();
                        return;
                    }
                    Thread.sleep(2000L);
                }
                emitter.complete();
            } catch (Exception ex) {
                log.debug("Jenkins SSE log stream closed for job '{}': {}", job, ex.getMessage());
                try {
                    emitter.completeWithError(ex);
                } catch (Exception ignored) {
                    // already closed
                }
            }
        });
        return emitter;
    }
}
