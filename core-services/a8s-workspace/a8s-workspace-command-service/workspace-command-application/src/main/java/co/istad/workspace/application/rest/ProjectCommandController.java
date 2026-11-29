package co.istad.workspace.application.rest;

import co.istad.workspace.application.dto.CreateProjectRequest;
import co.istad.workspace.application.dto.ProjectResponse;
import co.istad.workspace.domain.aggregate.ProjectAggregate;
import co.istad.workspace.service.port.input.CreateProjectUseCase;
import co.istad.workspace.service.port.input.GetProjectUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping({"/api/v1/projects", "/api/v1/projects/live", "/api/v1/projects/monolithic"})
@RequiredArgsConstructor
public class ProjectCommandController {

    private final CreateProjectUseCase createProjectUseCase;
    private final GetProjectUseCase getProjectUseCase;

    @GetMapping
    public ResponseEntity<List<ProjectResponse>> getAllProjects() {
        List<ProjectResponse> responses = getProjectUseCase.getAllProjects()
                .stream()
                .map(ProjectResponse::from)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/me")
    public ResponseEntity<List<ProjectResponse>> getMyProjects() {
        return getAllProjects();
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody CreateProjectRequest request) {
        CreateProjectUseCase.CreateProjectCommand command = new CreateProjectUseCase.CreateProjectCommand(
                request.workspaceId(),
                request.userUuid(),
                request.name(),
                request.architectureType(),
                request.repoUrl(),
                request.repoFullName(),
                request.repoProvider(),
                request.branch(),
                request.framework(),
                request.appPort(),
                request.autoDeployEnabled()
        );
        ProjectAggregate aggregate = createProjectUseCase.createProject(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(ProjectResponse.from(aggregate));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProjectResponse> getProjectById(@PathVariable UUID id) {
        return getProjectUseCase.getProjectById(id)
                .map(ProjectResponse::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<ProjectResponse>> getProjectsByWorkspaceId(@PathVariable UUID workspaceId) {
        List<ProjectResponse> responses = getProjectUseCase.getProjectsByWorkspaceId(workspaceId)
                .stream()
                .map(ProjectResponse::from)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}/environment")
    public ResponseEntity<Map<String, String>> getProjectEnvironment(@PathVariable UUID id) {
        return ResponseEntity.ok(Map.of("PORT", "8080", "NODE_ENV", "production"));
    }

    @PutMapping("/{id}/environment")
    public ResponseEntity<Map<String, Object>> updateProjectEnvironment(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, String> envVars) {
        return ResponseEntity.ok(Map.of("status", "UPDATED", "projectId", id));
    }

    @GetMapping("/{id}/releases")
    public ResponseEntity<List<Map<String, Object>>> getProjectReleases(@PathVariable UUID id) {
        return ResponseEntity.ok(List.of(
                Map.of("id", UUID.randomUUID().toString(), "version", "v1.0.0", "status", "DEPLOYED", "commit", "main")
        ));
    }

    @PostMapping({"/{id}/sync", "/{id}/redeploy"})
    public ResponseEntity<Map<String, Object>> syncOrRedeployProject(@PathVariable UUID id) {
        return ResponseEntity.ok(Map.of("status", "TRIGGERED", "projectId", id, "buildNumber", 1));
    }

    @GetMapping("/{id}/runtime-pods")
    public ResponseEntity<List<Map<String, Object>>> getRuntimePods(@PathVariable UUID id) {
        return ResponseEntity.ok(List.of(
                Map.of("name", "pod-" + id.toString().substring(0, 8), "status", "Running", "ready", true)
        ));
    }
}
