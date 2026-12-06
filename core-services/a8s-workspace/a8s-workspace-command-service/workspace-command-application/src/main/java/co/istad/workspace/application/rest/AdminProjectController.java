package co.istad.workspace.application.rest;

import co.istad.workspace.domain.aggregate.ProjectAggregate;
import co.istad.workspace.service.port.input.GetProjectUseCase;
import co.istad.workspace.service.port.output.ProjectRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/admin/projects")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminProjectController {

    private final GetProjectUseCase getProjectUseCase;
    private final ProjectRepositoryPort projectRepositoryPort;

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> listAllProjects() {
        List<Map<String, Object>> projects = getProjectUseCase.getAllProjects().stream()
                .sorted(Comparator.comparing(ProjectAggregate::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toAdminProjectDto)
                .toList();
        return ResponseEntity.ok(projects);
    }

    @PatchMapping("/{projectId}")
    public ResponseEntity<Map<String, Object>> updateProject(
            @PathVariable UUID projectId,
            @RequestBody Map<String, Object> body
    ) {
        return projectRepositoryPort.findById(projectId)
                .map(project -> {
                    if (body.get("name") instanceof String s && !s.isBlank()) project.setName(s.trim());
                    if (body.get("branch") instanceof String s && !s.isBlank()) project.setBranch(s.trim());
                    if (body.get("framework") instanceof String s) project.setFramework(s.trim());
                    if (body.get("status") instanceof String s && !s.isBlank()) project.setStatus(s.trim());
                    if (body.get("deployUrl") instanceof String s) project.setDeployUrl(s.trim());
                    if (body.get("repoFullName") instanceof String s) project.setRepoFullName(s.trim());
                    if (body.get("repoProvider") instanceof String s) project.setRepoProvider(s.trim());
                    if (body.get("repoUrl") instanceof String s) project.setRepoUrl(s.trim());
                    if (body.get("appPort") instanceof Number n) project.setAppPort(n.intValue());
                    if (body.get("autoDeployEnabled") instanceof Boolean b) project.setAutoDeployEnabled(b);
                    project.setUpdatedAt(Instant.now());
                    ProjectAggregate saved = projectRepositoryPort.save(project);
                    return ResponseEntity.ok(toAdminProjectDto(saved));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<Map<String, Object>> softDeleteProject(@PathVariable UUID projectId) {
        return projectRepositoryPort.findById(projectId)
                .map(project -> {
                    project.setStatus("DELETED");
                    project.setUpdatedAt(Instant.now());
                    ProjectAggregate saved = projectRepositoryPort.save(project);
                    return ResponseEntity.ok(toAdminProjectDto(saved));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{projectId}/restore")
    public ResponseEntity<Map<String, Object>> restoreProject(@PathVariable UUID projectId) {
        return projectRepositoryPort.findById(projectId)
                .map(project -> {
                    project.setStatus("ACTIVE");
                    project.setUpdatedAt(Instant.now());
                    ProjectAggregate saved = projectRepositoryPort.save(project);
                    return ResponseEntity.ok(toAdminProjectDto(saved));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    private Map<String, Object> toAdminProjectDto(ProjectAggregate p) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", p.getId() != null ? p.getId().toString() : null);
        map.put("name", p.getName());
        map.put("userId", p.getUserUuid() != null ? p.getUserUuid().toString() : null);
        map.put("username", null);
        map.put("userEmail", null);
        map.put("repoProvider", p.getRepoProvider());
        map.put("repoFullName", p.getRepoFullName());
        map.put("branch", p.getBranch());
        map.put("framework", p.getFramework());
        map.put("appPort", p.getAppPort());
        map.put("status", p.getStatus());
        map.put("autoDeployEnabled", p.isAutoDeployEnabled());
        map.put("deployUrl", p.getDeployUrl());
        map.put("deleted", "DELETED".equalsIgnoreCase(p.getStatus()));
        map.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : null);
        map.put("updatedAt", p.getUpdatedAt() != null ? p.getUpdatedAt().toString() : null);
        return map;
    }
}
