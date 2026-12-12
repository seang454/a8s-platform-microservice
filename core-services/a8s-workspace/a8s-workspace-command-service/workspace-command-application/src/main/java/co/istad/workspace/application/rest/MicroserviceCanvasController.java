package co.istad.workspace.application.rest;

import co.istad.a8scommonsecurity.util.PlanEntitlementGuard;
import co.istad.a8scommonsecurity.util.TenantSecurityUtils;
import co.istad.workspace.domain.aggregate.ProjectAggregate;
import co.istad.workspace.domain.aggregate.WorkspaceAggregate;
import co.istad.workspace.service.port.input.CreateProjectUseCase;
import co.istad.workspace.service.port.input.GetProjectUseCase;
import co.istad.workspace.service.port.input.GetWorkspaceUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.ObjectMapper;

import java.util.*;

@RestController
@RequestMapping("/api/v1/projects/microservices")
@RequiredArgsConstructor
@Slf4j
public class MicroserviceCanvasController {

    private final CreateProjectUseCase createProjectUseCase;
    private final GetProjectUseCase getProjectUseCase;
    private final GetWorkspaceUseCase getWorkspaceUseCase;
    private final PlanEntitlementGuard planEntitlementGuard;
    private final ObjectMapper objectMapper;

    @Value("${orchestrator.service-url:http://localhost:20266}")
    private String orchestratorServiceUrl;

    @Value("${platform.default-domain:seang.shop}")
    private String defaultPlatformDomain;

    private final RestTemplate restTemplate = new RestTemplate();

    public record CanvasEnvEntry(String name, String value, Boolean secret) {}

    public record CanvasRelationshipEntry(String name, String value) {}

    public record CanvasServiceItem(
            String name,
            String repoProvider,
            String repoUrl,
            String repoFullName,
            String serviceModule,
            String path,
            String manifest,
            String branch,
            Integer appPort,
            String serviceType,
            String framework,
            Boolean exposePublic,
            Boolean primaryPublic,
            String repoCredentialsId,
            List<CanvasEnvEntry> env,
            List<CanvasRelationshipEntry> relationships,
            List<String> dependsOn
    ) {}

    public record DeployMicroservicesRequest(
            String userId,
            String workspaceId,
            String projectName,
            String branch,
            String targetClusterId,
            String platformDomain,
            List<CanvasServiceItem> services
    ) {}

    @PostMapping
    public ResponseEntity<Map<String, Object>> createAndDeployMicroservices(
            @RequestBody DeployMicroservicesRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            Authentication authentication
    ) {
        if (request == null || !StringUtils.hasText(request.projectName())) {
            return ResponseEntity.badRequest().body(Map.of("message", "projectName is required."));
        }
        if (request.services() == null || request.services().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "At least one microservice is required."));
        }

        if (!TenantSecurityUtils.isAdmin(authentication)
                && !planEntitlementGuard.hasFeature(authentication, "MICROSERVICE_ROUTING")) {
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                    "message", "Microservice deployments require the Pro or Premium plan. Upgrade your workspace to continue.",
                    "requiredPlan", "PRO"
            ));
        }

        UUID ownerUserUuid = resolveUserUuid(request.userId(), authentication);
        if (ownerUserUuid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Could not resolve authenticated user ID."));
        }

        WorkspaceAggregate workspace = resolveWorkspace(request.workspaceId(), ownerUserUuid);
        if (workspace == null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "message", "Workspace not found. Complete onboarding first."
            ));
        }

        CanvasServiceItem primaryService = request.services().stream()
                .filter(s -> Boolean.TRUE.equals(s.primaryPublic()) || "gateway".equalsIgnoreCase(s.serviceType()))
                .findFirst()
                .orElse(request.services().getFirst());

        CreateProjectUseCase.CreateProjectCommand command = new CreateProjectUseCase.CreateProjectCommand(
                workspace.getId(),
                ownerUserUuid,
                request.projectName().trim(),
                "MICROSERVICES",
                primaryService.repoUrl(),
                primaryService.repoFullName(),
                StringUtils.hasText(primaryService.repoProvider()) ? primaryService.repoProvider().toUpperCase() : "GITHUB",
                StringUtils.hasText(request.branch()) ? request.branch().trim() : "main",
                StringUtils.hasText(primaryService.framework()) ? primaryService.framework().trim() : "microservices",
                primaryService.appPort() != null ? primaryService.appPort() : 8080,
                true
        );

        ProjectAggregate created = createProjectUseCase.createProject(command);
        return triggerOrchestratorDeploy(created, workspace, ownerUserUuid, request, authHeader, HttpStatus.CREATED);
    }

    @PutMapping("/{id}/canvas")
    public ResponseEntity<Map<String, Object>> updateAndRedeployMicroservices(
            @PathVariable UUID id,
            @RequestBody DeployMicroservicesRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            Authentication authentication
    ) {
        if (request == null || request.services() == null || request.services().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "At least one microservice is required."));
        }

        Optional<ProjectAggregate> existingOpt = getProjectUseCase.getProjectById(id);
        if (existingOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Microservice project not found."));
        }

        ProjectAggregate project = existingOpt.get();
        if (!TenantSecurityUtils.canAccessOwner(project.getUserUuid(), authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Forbidden."));
        }

        WorkspaceAggregate workspace = getWorkspaceUseCase.getWorkspaceById(project.getWorkspaceId())
                .orElseGet(() -> resolveWorkspace(request.workspaceId(), project.getUserUuid()));
        if (workspace == null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Workspace not found."));
        }

        return triggerOrchestratorDeploy(project, workspace, project.getUserUuid(), request, authHeader, HttpStatus.OK);
    }

    @SuppressWarnings("unchecked")
    private ResponseEntity<Map<String, Object>> triggerOrchestratorDeploy(
            ProjectAggregate project,
            WorkspaceAggregate workspace,
            UUID ownerUserUuid,
            DeployMicroservicesRequest request,
            String authHeader,
            HttpStatus successStatus
    ) {
        String servicesJson;
        try {
            servicesJson = buildJenkinsServicesJson(request.services(), request.branch());
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Failed to serialize services payload: " + ex.getMessage()));
        }

        UUID parsedClusterId = tryParseUuid(request.targetClusterId());
        String targetCluster = parsedClusterId != null
                ? "cluster-" + parsedClusterId
                : (StringUtils.hasText(request.targetClusterId()) ? request.targetClusterId().trim() : "");

        Map<String, Object> orchestratorBody = new LinkedHashMap<>();
        orchestratorBody.put("projectId", project.getId());
        orchestratorBody.put("clusterId", parsedClusterId);
        orchestratorBody.put("userId", ownerUserUuid.toString());
        orchestratorBody.put("workspaceId", StringUtils.hasText(workspace.getNamespace())
                ? workspace.getNamespace()
                : workspace.getId().toString());
        orchestratorBody.put("projectName", StringUtils.hasText(request.projectName())
                ? request.projectName().trim()
                : project.getName());
        orchestratorBody.put("platformDomain", StringUtils.hasText(request.platformDomain())
                ? request.platformDomain().trim()
                : defaultPlatformDomain);
        orchestratorBody.put("gitopsBranch", "main");
        orchestratorBody.put("targetCluster", targetCluster);
        orchestratorBody.put("servicesJson", servicesJson);
        orchestratorBody.put("enableSonarQubeScan", false);
        orchestratorBody.put("uploadDefectDojo", true);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (StringUtils.hasText(authHeader)) {
            headers.set(HttpHeaders.AUTHORIZATION, authHeader);
        }

        String url = orchestratorServiceUrl.replaceAll("/+$", "") + "/api/v1/pipelines/microservices/deploy";
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", project.getId().toString());
        response.put("projectId", project.getId().toString());
        response.put("projectName", project.getName());
        response.put("workspaceId", workspace.getId().toString());
        response.put("targetCluster", targetCluster);
        response.put("jenkinsJobName", "deploy-microservices");

        try {
            ResponseEntity<Map> orchResp = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    new HttpEntity<>(orchestratorBody, headers),
                    Map.class
            );
            Map<String, Object> orchBody = orchResp.getBody();
            if (orchBody != null) {
                response.put("pipelineId", orchBody.get("pipelineId"));
                response.put("jenkinsJobName", orchBody.getOrDefault("jenkinsJobName", "deploy-microservices"));
                response.put("queueUrl", orchBody.get("queueUrl"));
                response.put("queueItemId", orchBody.get("queueItemId"));
                response.put("triggered", orchBody.getOrDefault("triggered", true));
                response.put("status", orchBody.getOrDefault("status", "QUEUED"));
                response.put("message", orchBody.get("message"));
            }
            return ResponseEntity.status(successStatus).body(response);
        } catch (Exception ex) {
            log.error("Failed to call orchestrator-service at {}: {}", url, ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of(
                    "id", project.getId().toString(),
                    "projectId", project.getId().toString(),
                    "message", "Project saved, but triggering Jenkins via orchestrator-service failed: " + ex.getMessage()
            ));
        }
    }

    private String buildJenkinsServicesJson(List<CanvasServiceItem> services, String defaultBranch) throws Exception {
        List<Map<String, Object>> jenkinsServices = new ArrayList<>();
        for (CanvasServiceItem svc : services) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", svc.name() != null ? svc.name().trim() : "service");
            item.put("serviceType", StringUtils.hasText(svc.serviceType()) ? svc.serviceType().trim() : "internal");
            item.put("repoUrl", svc.repoUrl() != null ? svc.repoUrl().trim() : "");
            item.put("branch", StringUtils.hasText(svc.branch())
                    ? svc.branch().trim()
                    : (StringUtils.hasText(defaultBranch) ? defaultBranch.trim() : "main"));
            item.put("repoCredentialsId", svc.repoCredentialsId() != null ? svc.repoCredentialsId().trim() : "");
            item.put("framework", svc.framework() != null ? svc.framework().trim() : "");
            item.put("appPort", String.valueOf(svc.appPort() != null && svc.appPort() > 0 ? svc.appPort() : 8080));
            item.put("imageTag", "");
            item.put("servicePath", StringUtils.hasText(svc.path()) ? svc.path().trim() : ".");
            item.put("serviceModule", svc.serviceModule() != null ? svc.serviceModule().trim() : "");
            item.put("exposePublic", Boolean.TRUE.equals(svc.exposePublic()));
            item.put("primaryPublic", Boolean.TRUE.equals(svc.primaryPublic()));
            item.put("envJson", svc.env() != null && !svc.env().isEmpty()
                    ? objectMapper.writeValueAsString(svc.env())
                    : "[]");
            item.put("relationships", svc.relationships() != null ? svc.relationships() : List.of());
            item.put("dependsOn", svc.dependsOn() != null ? svc.dependsOn() : List.of());
            jenkinsServices.add(item);
        }
        return objectMapper.writeValueAsString(jenkinsServices);
    }

    private UUID resolveUserUuid(String rawUserId, Authentication authentication) {
        UUID callerId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerId != null && !TenantSecurityUtils.isAdmin(authentication)) {
            return callerId;
        }
        UUID parsed = tryParseUuid(rawUserId);
        return parsed != null ? parsed : callerId;
    }

    private WorkspaceAggregate resolveWorkspace(String rawWorkspaceId, UUID ownerUserUuid) {
        UUID parsedWsId = tryParseUuid(rawWorkspaceId);
        if (parsedWsId != null) {
            Optional<WorkspaceAggregate> found = getWorkspaceUseCase.getWorkspaceById(parsedWsId);
            if (found.isPresent()) {
                return found.get();
            }
        }
        List<WorkspaceAggregate> userWorkspaces = getWorkspaceUseCase.getWorkspacesByUserUuid(ownerUserUuid);
        return userWorkspaces.isEmpty() ? null : userWorkspaces.getFirst();
    }

    private static UUID tryParseUuid(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
