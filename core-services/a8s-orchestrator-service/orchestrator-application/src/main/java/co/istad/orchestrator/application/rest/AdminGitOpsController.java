package co.istad.orchestrator.application.rest;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/admin/gitops")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminGitOpsController {

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> getGitOpsOverview() {
        List<Map<String, Object>> stats = List.of(
                Map.of("label", "Managed Apps", "value", "0", "icon", "apps", "color", "text-primary", "bgColor", "bg-primary/10"),
                Map.of("label", "Healthy", "value", "0", "icon", "check", "color", "text-emerald-500", "bgColor", "bg-emerald-500/10"),
                Map.of("label", "Syncing", "value", "0", "icon", "sync", "color", "text-amber-500", "bgColor", "bg-amber-500/10"),
                Map.of("label", "Out of Sync", "value", "0", "icon", "alert", "color", "text-red-500", "bgColor", "bg-red-500/10")
        );
        return ResponseEntity.ok(Map.of(
                "stats", stats,
                "apps", List.of()
        ));
    }

    @GetMapping("/apps")
    public ResponseEntity<List<Map<String, Object>>> listApps() {
        return ResponseEntity.ok(List.of());
    }

    @PostMapping("/apps/{id}/{action}")
    public ResponseEntity<Map<String, Object>> triggerAppAction(
            @PathVariable String id,
            @PathVariable String action
    ) {
        Map<String, Object> app = new LinkedHashMap<>();
        app.put("id", id);
        app.put("name", id);
        app.put("repo", "gitops-db-cluster");
        app.put("updatedAt", Instant.now().toString());
        app.put("branch", "main");
        app.put("commit", "HEAD");
        app.put("commitMsg", "Triggered " + action + " via A8S Admin");
        app.put("status", "healthy");
        app.put("pipeline", List.of());
        app.put("logs", List.of("[" + Instant.now() + "] Action '" + action + "' accepted for app " + id));
        app.put("syncLogs", List.of("[" + Instant.now() + "] Argo CD sync requested"));
        return ResponseEntity.ok(Map.of(
                "app", app,
                "lines", List.of("Action '" + action + "' triggered for " + id)
        ));
    }
}
