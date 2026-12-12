package co.istad.cluster.application.agent;

import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.domain.enums.ClusterStatus;
import co.istad.cluster.service.dto.ClusterAlertPayload;
import co.istad.cluster.service.port.output.AgentProxyPort;
import co.istad.cluster.service.port.output.ClusterEventPublisherPort;
import co.istad.cluster.service.port.output.ClusterRepositoryPort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Universal health watcher for ALL cluster types (Full Bootstrapped, Fresh, and Imported / BYOC).
 * Uses the existing a8s-agent tunnel (WebSocket or gRPC) to detect:
 * 1. Agent disconnect (> disconnectGraceSeconds) and reconnect recovery
 * 2. Node NotReady / DiskPressure / MemoryPressure / PIDPressure
 * 3. Pod CrashLoopBackOff / OOMKilled / ImagePullBackOff / ErrImagePull
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClusterHealthAlertScheduler {

    private static final Set<String> BAD_WAITING_REASONS = Set.of(
            "CrashLoopBackOff", "ImagePullBackOff", "ErrImagePull", "CreateContainerConfigError"
    );

    private final ClusterRepositoryPort clusterRepositoryPort;
    private final AgentProxyPort agentProxyPort;
    private final ClusterEventPublisherPort eventPublisherPort;
    private final ObjectMapper objectMapper;

    @Value("${a8s.alerts.enabled:true}")
    private boolean alertsEnabled;

    @Value("${a8s.alerts.disconnect-grace-seconds:60}")
    private long disconnectGraceSeconds;

    @Value("${a8s.alerts.cpu-threshold-percent:85}")
    private double cpuThresholdPercent;

    @Value("${a8s.alerts.memory-threshold-percent:85}")
    private double memoryThresholdPercent;

    private final Set<UUID> seenConnected = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Instant> disconnectedSince = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> activeAlerts = new ConcurrentHashMap<>();
    private final Set<UUID> pollingInFlight = ConcurrentHashMap.newKeySet();

    @Scheduled(fixedDelayString = "${a8s.alerts.health-poll-ms:60000}", initialDelayString = "45000")
    public void pollClusterHealth() {
        if (!alertsEnabled) {
            return;
        }
        List<ClusterAggregate> clusters;
        try {
            clusters = clusterRepositoryPort.findAll();
        } catch (Exception ex) {
            log.debug("Skipping cluster health alert poll: {}", ex.getMessage());
            return;
        }

        for (ClusterAggregate cluster : clusters) {
            if (cluster.getId() == null || cluster.getStatus() == ClusterStatus.DELETING || cluster.getStatus() == ClusterStatus.PENDING) {
                continue;
            }
            UUID clusterId = cluster.getId();
            boolean connected = agentProxyPort.isAgentConnected(clusterId);
            String mode = resolveClusterMode(cluster);

            if (connected) {
                seenConnected.add(clusterId);
                disconnectedSince.remove(clusterId);
                if (clearActiveAlert(clusterId, "AGENT_DISCONNECTED")) {
                    eventPublisherPort.publishClusterAlertResolved(new ClusterAlertPayload(
                            cluster.getWorkspaceId(),
                            clusterId,
                            cluster.getName(),
                            mode,
                            "DISCONNECT",
                            "RESOLVED",
                            "AGENT_DISCONNECTED",
                            "Cluster Agent Reconnected",
                            "The a8s-agent for cluster '" + cluster.getName() + "' has reconnected and the cluster tunnel is healthy again."
                    ));
                }

                if (pollingInFlight.add(clusterId)) {
                    Thread.startVirtualThread(() -> {
                        try {
                            inspectNodesAndPods(cluster, mode);
                        } catch (Exception ex) {
                            log.debug("Health inspection skipped for cluster {}: {}", cluster.getName(), ex.getMessage());
                        } finally {
                            pollingInFlight.remove(clusterId);
                        }
                    });
                }
            } else if (seenConnected.contains(clusterId) || cluster.getStatus() == ClusterStatus.ACTIVE) {
                Instant since = disconnectedSince.computeIfAbsent(clusterId, k -> Instant.now());
                long offlineSecs = Duration.between(since, Instant.now()).getSeconds();
                if (offlineSecs >= disconnectGraceSeconds) {
                    markActiveAlert(clusterId, "AGENT_DISCONNECTED");
                    eventPublisherPort.publishClusterAlertFired(new ClusterAlertPayload(
                            cluster.getWorkspaceId(),
                            clusterId,
                            cluster.getName(),
                            mode,
                            "DISCONNECT",
                            "CRITICAL",
                            "AGENT_DISCONNECTED",
                            "Cluster Agent Offline / Disconnected",
                            "The a8s-agent on cluster '" + cluster.getName() + "' has been unreachable for " + offlineSecs + "s. "
                                    + "Check node connectivity or `kubectl -n a8s-system get pods`."
                    ));
                }
            }
        }
    }

    private void inspectNodesAndPods(ClusterAggregate cluster, String mode) {
        UUID clusterId = cluster.getId();

        // 1. Node Health Check + Allocatable Capacity Map (for CPU/Memory threshold evaluation)
        Map<String, double[]> nodeAllocatable = new HashMap<>();
        AgentProxyPort.K8sApiResponse nodesResp = agentProxyPort.sendApiRequest(clusterId, "GET", "/api/v1/nodes", null, null);
        if (nodesResp != null && nodesResp.statusCode() >= 200 && nodesResp.statusCode() < 300 && nodesResp.body() != null) {
            nodeAllocatable = extractNodeAllocatable(nodesResp.body());
            List<String> unhealthyNodes = extractUnhealthyNodes(nodesResp.body());
            if (!unhealthyNodes.isEmpty()) {
                markActiveAlert(clusterId, "NODE_UNHEALTHY");
                eventPublisherPort.publishClusterAlertFired(new ClusterAlertPayload(
                        cluster.getWorkspaceId(),
                        clusterId,
                        cluster.getName(),
                        mode,
                        "NODE",
                        "CRITICAL",
                        "NODE_UNHEALTHY",
                        unhealthyNodes.size() + " Node(s) Unhealthy",
                        "Unhealthy nodes detected:\n- " + String.join("\n- ", unhealthyNodes)
                ));
            } else if (clearActiveAlert(clusterId, "NODE_UNHEALTHY")) {
                eventPublisherPort.publishClusterAlertResolved(new ClusterAlertPayload(
                        cluster.getWorkspaceId(),
                        clusterId,
                        cluster.getName(),
                        mode,
                        "NODE",
                        "RESOLVED",
                        "NODE_UNHEALTHY",
                        "All Cluster Nodes Healthy",
                        "All nodes in cluster '" + cluster.getName() + "' are now Ready with no resource pressure."
                ));
            }
        }

        // 2. Pod CrashLoop / OOMKilled / ImagePullBackOff Check
        AgentProxyPort.K8sApiResponse podsResp = agentProxyPort.sendApiRequest(clusterId, "GET", "/api/v1/pods", null, null);
        if (podsResp != null && podsResp.statusCode() >= 200 && podsResp.statusCode() < 300 && podsResp.body() != null) {
            List<String> badPods = extractCrashingPods(podsResp.body());
            if (!badPods.isEmpty()) {
                markActiveAlert(clusterId, "POD_UNHEALTHY");
                List<String> sample = badPods.size() > 10 ? badPods.subList(0, 10) : badPods;
                String extra = badPods.size() > 10 ? "\n... and " + (badPods.size() - 10) + " more pod(s)" : "";
                eventPublisherPort.publishClusterAlertFired(new ClusterAlertPayload(
                        cluster.getWorkspaceId(),
                        clusterId,
                        cluster.getName(),
                        mode,
                        "POD",
                        "WARNING",
                        "POD_UNHEALTHY",
                        badPods.size() + " Pod(s) Crashing or Failing",
                        "Affected pods:\n- " + String.join("\n- ", sample) + extra
                ));
            } else if (clearActiveAlert(clusterId, "POD_UNHEALTHY")) {
                eventPublisherPort.publishClusterAlertResolved(new ClusterAlertPayload(
                        cluster.getWorkspaceId(),
                        clusterId,
                        cluster.getName(),
                        mode,
                        "POD",
                        "RESOLVED",
                        "POD_UNHEALTHY",
                        "Pod Crash/Failure Alert Resolved",
                        "All previously failing pods in cluster '" + cluster.getName() + "' have recovered."
                ));
            }
        }

        // 3. Node CPU & Memory Threshold Check via Kubernetes Metrics API (works on K3s, Full Bootstrapped, and BYOC with metrics-server)
        if (!nodeAllocatable.isEmpty()) {
            AgentProxyPort.K8sApiResponse metricsResp = agentProxyPort.sendApiRequest(
                    clusterId, "GET", "/apis/metrics.k8s.io/v1beta1/nodes", null, null);
            if (metricsResp != null && metricsResp.statusCode() >= 200 && metricsResp.statusCode() < 300 && metricsResp.body() != null) {
                List<String> highUsage = extractHighResourceNodes(metricsResp.body(), nodeAllocatable);
                if (!highUsage.isEmpty()) {
                    markActiveAlert(clusterId, "NODE_HIGH_USAGE");
                    eventPublisherPort.publishClusterAlertFired(new ClusterAlertPayload(
                            cluster.getWorkspaceId(),
                            clusterId,
                            cluster.getName(),
                            mode,
                            "METRIC",
                            "WARNING",
                            "NODE_HIGH_USAGE",
                            "High Node CPU / Memory Usage",
                            "Threshold exceeded (CPU >= " + (int) cpuThresholdPercent + "% or Memory >= " + (int) memoryThresholdPercent + "%):\n- "
                                    + String.join("\n- ", highUsage)
                    ));
                } else if (clearActiveAlert(clusterId, "NODE_HIGH_USAGE")) {
                    eventPublisherPort.publishClusterAlertResolved(new ClusterAlertPayload(
                            cluster.getWorkspaceId(),
                            clusterId,
                            cluster.getName(),
                            mode,
                            "METRIC",
                            "RESOLVED",
                            "NODE_HIGH_USAGE",
                            "Node CPU / Memory Usage Back to Normal",
                            "All nodes in cluster '" + cluster.getName() + "' are now below CPU/Memory alert thresholds."
                    ));
                }
            }
        }
    }

    private List<String> extractUnhealthyNodes(String json) {
        List<String> issues = new ArrayList<>();
        try {
            JsonNode items = objectMapper.readTree(json).path("items");
            if (!items.isArray()) return issues;
            for (JsonNode node : items) {
                String name = node.path("metadata").path("name").asText("unknown");
                List<String> reasons = new ArrayList<>();
                for (JsonNode cond : node.path("status").path("conditions")) {
                    String type = cond.path("type").asText("");
                    String status = cond.path("status").asText("");
                    if ("Ready".equals(type) && !"True".equalsIgnoreCase(status)) {
                        reasons.add("NotReady (" + cond.path("reason").asText("Unknown") + ")");
                    } else if (("MemoryPressure".equals(type) || "DiskPressure".equals(type) || "PIDPressure".equals(type))
                            && "True".equalsIgnoreCase(status)) {
                        reasons.add(type);
                    }
                }
                if (!reasons.isEmpty()) {
                    issues.add(name + ": " + String.join(", ", reasons));
                }
            }
        } catch (Exception ex) {
            log.debug("Failed to parse /api/v1/nodes response: {}", ex.getMessage());
        }
        return issues;
    }

    private List<String> extractCrashingPods(String json) {
        List<String> issues = new ArrayList<>();
        try {
            JsonNode items = objectMapper.readTree(json).path("items");
            if (!items.isArray()) return issues;
            for (JsonNode pod : items) {
                String phase = pod.path("status").path("phase").asText("");
                if ("Succeeded".equalsIgnoreCase(phase)) {
                    continue;
                }
                String ns = pod.path("metadata").path("namespace").asText("default");
                String name = pod.path("metadata").path("name").asText("unknown");
                String problem = findContainerProblem(pod.path("status").path("containerStatuses"));
                if (problem == null) {
                    problem = findContainerProblem(pod.path("status").path("initContainerStatuses"));
                }
                if (problem != null) {
                    issues.add(ns + "/" + name + " (" + problem + ")");
                }
            }
        } catch (Exception ex) {
            log.debug("Failed to parse /api/v1/pods response: {}", ex.getMessage());
        }
        return issues;
    }

    private String findContainerProblem(JsonNode statuses) {
        if (!statuses.isArray()) return null;
        for (JsonNode cs : statuses) {
            String waitingReason = cs.path("state").path("waiting").path("reason").asText("");
            if (BAD_WAITING_REASONS.contains(waitingReason)) {
                return waitingReason;
            }
            String termReason = cs.path("state").path("terminated").path("reason").asText("");
            if ("OOMKilled".equals(termReason)) {
                return "OOMKilled";
            }
            String lastTermReason = cs.path("lastState").path("terminated").path("reason").asText("");
            int restarts = cs.path("restartCount").asInt(0);
            if ("OOMKilled".equals(lastTermReason) && restarts > 0 && !cs.path("ready").asBoolean(true)) {
                return "OOMKilled (restarts=" + restarts + ")";
            }
        }
        return null;
    }

    private Map<String, double[]> extractNodeAllocatable(String json) {
        Map<String, double[]> map = new HashMap<>();
        try {
            JsonNode items = objectMapper.readTree(json).path("items");
            if (!items.isArray()) return map;
            for (JsonNode node : items) {
                String name = node.path("metadata").path("name").asText("");
                if (name.isBlank()) continue;
                JsonNode alloc = node.path("status").path("allocatable");
                double cpuMillis = parseCpuMillis(alloc.path("cpu").asText("0"));
                double memBytes = parseMemBytes(alloc.path("memory").asText("0"));
                if (cpuMillis > 0 && memBytes > 0) {
                    map.put(name, new double[]{cpuMillis, memBytes});
                }
            }
        } catch (Exception ignored) {
        }
        return map;
    }

    private List<String> extractHighResourceNodes(String metricsJson, Map<String, double[]> allocatable) {
        List<String> breaches = new ArrayList<>();
        try {
            JsonNode items = objectMapper.readTree(metricsJson).path("items");
            if (!items.isArray()) return breaches;
            for (JsonNode item : items) {
                String name = item.path("metadata").path("name").asText("");
                double[] cap = allocatable.get(name);
                if (cap == null) continue;
                double usedCpu = parseCpuMillis(item.path("usage").path("cpu").asText("0"));
                double usedMem = parseMemBytes(item.path("usage").path("memory").asText("0"));
                double cpuPct = (usedCpu / cap[0]) * 100.0;
                double memPct = (usedMem / cap[1]) * 100.0;
                if (cpuPct >= cpuThresholdPercent || memPct >= memoryThresholdPercent) {
                    breaches.add(String.format("%s: CPU %.1f%%, Memory %.1f%%", name, cpuPct, memPct));
                }
            }
        } catch (Exception ignored) {
        }
        return breaches;
    }

    private double parseCpuMillis(String raw) {
        if (raw == null || raw.isBlank()) return 0;
        String s = raw.trim();
        try {
            if (s.endsWith("n")) return Double.parseDouble(s.substring(0, s.length() - 1)) / 1_000_000.0;
            if (s.endsWith("u")) return Double.parseDouble(s.substring(0, s.length() - 1)) / 1_000.0;
            if (s.endsWith("m")) return Double.parseDouble(s.substring(0, s.length() - 1));
            return Double.parseDouble(s) * 1000.0;
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private double parseMemBytes(String raw) {
        if (raw == null || raw.isBlank()) return 0;
        String s = raw.trim();
        try {
            if (s.endsWith("Ki")) return Double.parseDouble(s.substring(0, s.length() - 2)) * 1024.0;
            if (s.endsWith("Mi")) return Double.parseDouble(s.substring(0, s.length() - 2)) * 1024.0 * 1024.0;
            if (s.endsWith("Gi")) return Double.parseDouble(s.substring(0, s.length() - 2)) * 1024.0 * 1024.0 * 1024.0;
            if (s.endsWith("Ti")) return Double.parseDouble(s.substring(0, s.length() - 2)) * 1024.0 * 1024.0 * 1024.0 * 1024.0;
            if (s.endsWith("K")) return Double.parseDouble(s.substring(0, s.length() - 1)) * 1_000.0;
            if (s.endsWith("M")) return Double.parseDouble(s.substring(0, s.length() - 1)) * 1_000_000.0;
            if (s.endsWith("G")) return Double.parseDouble(s.substring(0, s.length() - 1)) * 1_000_000_000.0;
            return Double.parseDouble(s);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private String resolveClusterMode(ClusterAggregate cluster) {
        if ("SELL".equalsIgnoreCase(cluster.getPlanTierTag())) {
            return cluster.getStatus() == ClusterStatus.ACTIVE ? "FULL_BOOTSTRAPPED" : "FRESH_PLATFORM";
        }
        return cluster.getStatus() == ClusterStatus.ACTIVE ? "BYOC_BOOTSTRAPPED" : "IMPORTED_BYOC";
    }

    private void markActiveAlert(UUID clusterId, String alertKey) {
        activeAlerts.computeIfAbsent(clusterId, k -> ConcurrentHashMap.newKeySet()).add(alertKey);
    }

    private boolean clearActiveAlert(UUID clusterId, String alertKey) {
        Set<String> set = activeAlerts.get(clusterId);
        return set != null && set.remove(alertKey);
    }
}
