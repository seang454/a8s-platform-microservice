package co.istad.monitoring.application.rest;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/admin/monitoring")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminMonitoringController {

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> getMonitoringOverview(
            @RequestParam(value = "namespace", required = false, defaultValue = "all") String namespace
    ) {
        Map<String, Object> nsMetrics = new LinkedHashMap<>();
        nsMetrics.put("totalPods", 0);
        nsMetrics.put("runningPods", 0);
        nsMetrics.put("pendingPods", 0);
        nsMetrics.put("failedPods", 0);
        nsMetrics.put("cpuCores", 0.0);
        nsMetrics.put("memoryBytes", 0L);
        nsMetrics.put("restartsLastHour", 0);
        nsMetrics.put("networkReceiveBytesPerSecond", 0.0);
        nsMetrics.put("networkTransmitBytesPerSecond", 0.0);
        nsMetrics.put("cpuRequestsUsed", 0.0);
        nsMetrics.put("cpuRequestsLimit", 0.0);
        nsMetrics.put("memoryRequestsUsed", 0.0);
        nsMetrics.put("memoryRequestsLimit", 0.0);
        nsMetrics.put("storageRequestsUsed", 0.0);
        nsMetrics.put("storageRequestsLimit", 0.0);
        nsMetrics.put("cpuLimitsUsed", 0.0);
        nsMetrics.put("cpuLimitsLimit", 0.0);
        nsMetrics.put("memoryLimitsUsed", 0.0);
        nsMetrics.put("memoryLimitsLimit", 0.0);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("namespace", namespace);
        response.put("generatedAt", Instant.now().toString());
        response.put("clusters", List.of());
        response.put("namespaceMetrics", nsMetrics);
        response.put("namespaceSeries", List.of());
        response.put("projects", List.of());
        return ResponseEntity.ok(response);
    }
}
