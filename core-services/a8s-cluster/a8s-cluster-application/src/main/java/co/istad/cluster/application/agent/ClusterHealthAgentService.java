package co.istad.cluster.application.agent;

import co.istad.cluster.service.port.output.AgentProxyPort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClusterHealthAgentService {

    private static final Pattern QUANTITY_PATTERN = Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)([a-zA-Z]*)$");

    private final AgentSessionRegistry agentSessionRegistry;
    private final ObjectMapper objectMapper;

    public record NodeHealthMetric(
            String nodeName,
            boolean ready,
            List<String> roles,
            String kubeletVersion,
            double cpuUsageCores,
            double cpuCapacityCores,
            long memoryUsageBytes,
            long memoryCapacityBytes
    ) {}

    public record ClusterHealthResponse(
            boolean connected,
            String errorMessage,
            int totalPods,
            int runningPods,
            int failedPods,
            int totalDeployments,
            int readyDeployments,
            boolean metricsServerAvailable,
            List<NodeHealthMetric> nodes
    ) {}

    public ClusterHealthResponse fetchClusterHealth(UUID clusterId) {
        if (!agentSessionRegistry.isConnected(clusterId)) {
            return new ClusterHealthResponse(
                    false,
                    "a8s-agent is not connected for this cluster. Ensure the agent pod is running inside the cluster.",
                    0, 0, 0, 0, 0, false, List.of()
            );
        }

        CompletableFuture<AgentProxyPort.K8sApiResponse> nodesFuture = CompletableFuture.supplyAsync(
                () -> agentSessionRegistry.sendApiRequest(clusterId, "GET", "/api/v1/nodes", null, "application/json")
        );
        CompletableFuture<AgentProxyPort.K8sApiResponse> metricsFuture = CompletableFuture.supplyAsync(
                () -> agentSessionRegistry.sendApiRequest(clusterId, "GET", "/apis/metrics.k8s.io/v1beta1/nodes", null, "application/json")
        );
        CompletableFuture<AgentProxyPort.K8sApiResponse> podsFuture = CompletableFuture.supplyAsync(
                () -> agentSessionRegistry.sendApiRequest(clusterId, "GET", "/api/v1/pods", null, "application/json")
        );
        CompletableFuture<AgentProxyPort.K8sApiResponse> deploymentsFuture = CompletableFuture.supplyAsync(
                () -> agentSessionRegistry.sendApiRequest(clusterId, "GET", "/apis/apps/v1/deployments", null, "application/json")
        );

        AgentProxyPort.K8sApiResponse nodesResp = nodesFuture.join();
        AgentProxyPort.K8sApiResponse metricsResp = metricsFuture.join();
        AgentProxyPort.K8sApiResponse podsResp = podsFuture.join();
        AgentProxyPort.K8sApiResponse deploymentsResp = deploymentsFuture.join();

        List<String> warnings = new ArrayList<>();

        // 1. Parse live metrics-server usage (optional)
        boolean metricsServerAvailable = false;
        Map<String, Double> cpuUsageByNode = new HashMap<>();
        Map<String, Long> memUsageByNode = new HashMap<>();
        if (metricsResp.statusCode() >= 200 && metricsResp.statusCode() < 300) {
            try {
                JsonNode root = objectMapper.readTree(metricsResp.body());
                JsonNode items = root.path("items");
                if (items.isArray()) {
                    metricsServerAvailable = true;
                    for (JsonNode item : items) {
                        String nodeName = item.path("metadata").path("name").asText("");
                        if (!nodeName.isBlank()) {
                            cpuUsageByNode.put(nodeName, parseCpuCores(item.path("usage").path("cpu").asText("0")));
                            memUsageByNode.put(nodeName, parseMemoryBytes(item.path("usage").path("memory").asText("0")));
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not parse node metrics for cluster {}: {}", clusterId, ex.getMessage());
            }
        }

        // 2. Parse nodes
        List<NodeHealthMetric> nodes = new ArrayList<>();
        if (nodesResp.statusCode() >= 200 && nodesResp.statusCode() < 300) {
            try {
                JsonNode root = objectMapper.readTree(nodesResp.body());
                JsonNode items = root.path("items");
                if (items.isArray()) {
                    for (JsonNode item : items) {
                        JsonNode metadata = item.path("metadata");
                        JsonNode status = item.path("status");
                        String nodeName = metadata.path("name").asText("unknown");

                        boolean ready = false;
                        JsonNode conditions = status.path("conditions");
                        if (conditions.isArray()) {
                            for (JsonNode cond : conditions) {
                                if ("Ready".equalsIgnoreCase(cond.path("type").asText())) {
                                    ready = "True".equalsIgnoreCase(cond.path("status").asText());
                                    break;
                                }
                            }
                        }

                        List<String> roles = new ArrayList<>();
                        JsonNode labels = metadata.path("labels");
                        if (labels.isObject()) {
                            Iterator<String> fieldNames = labels.fieldNames();
                            while (fieldNames.hasNext()) {
                                String key = fieldNames.next();
                                if (key.startsWith("node-role.kubernetes.io/")) {
                                    String role = key.substring("node-role.kubernetes.io/".length());
                                    if (!role.isBlank()) {
                                        roles.add(role);
                                    }
                                }
                            }
                        }
                        if (roles.isEmpty()) {
                            roles.add("worker");
                        }

                        String kubeletVersion = status.path("nodeInfo").path("kubeletVersion").asText("");
                        JsonNode allocatable = status.path("allocatable");
                        JsonNode capacity = status.path("capacity");
                        String cpuStr = !allocatable.path("cpu").asText("").isBlank()
                                ? allocatable.path("cpu").asText("")
                                : capacity.path("cpu").asText("0");
                        String memStr = !allocatable.path("memory").asText("").isBlank()
                                ? allocatable.path("memory").asText("")
                                : capacity.path("memory").asText("0");

                        double cpuCap = parseCpuCores(cpuStr);
                        long memCap = parseMemoryBytes(memStr);

                        nodes.add(new NodeHealthMetric(
                                nodeName,
                                ready,
                                roles,
                                kubeletVersion,
                                cpuUsageByNode.getOrDefault(nodeName, 0.0),
                                cpuCap,
                                memUsageByNode.getOrDefault(nodeName, 0L),
                                memCap
                        ));
                    }
                }
            } catch (Exception ex) {
                warnings.add("Failed to parse /api/v1/nodes: " + ex.getMessage());
            }
        } else {
            warnings.add("Nodes API returned HTTP " + nodesResp.statusCode());
        }

        // 3. Parse pods
        int totalPods = 0;
        int runningPods = 0;
        int failedPods = 0;
        if (podsResp.statusCode() >= 200 && podsResp.statusCode() < 300) {
            try {
                JsonNode items = objectMapper.readTree(podsResp.body()).path("items");
                if (items.isArray()) {
                    totalPods = items.size();
                    for (JsonNode pod : items) {
                        String phase = pod.path("status").path("phase").asText("");
                        if ("Running".equalsIgnoreCase(phase)) {
                            runningPods++;
                        } else if ("Failed".equalsIgnoreCase(phase)) {
                            failedPods++;
                        }
                    }
                }
            } catch (Exception ex) {
                warnings.add("Failed to parse /api/v1/pods: " + ex.getMessage());
            }
        } else {
            warnings.add("Pods API returned HTTP " + podsResp.statusCode());
        }

        // 4. Parse deployments
        int totalDeployments = 0;
        int readyDeployments = 0;
        if (deploymentsResp.statusCode() >= 200 && deploymentsResp.statusCode() < 300) {
            try {
                JsonNode items = objectMapper.readTree(deploymentsResp.body()).path("items");
                if (items.isArray()) {
                    totalDeployments = items.size();
                    for (JsonNode dep : items) {
                        int desired = dep.path("spec").path("replicas").asInt(1);
                        int ready = dep.path("status").path("readyReplicas").asInt(0);
                        if (desired == 0 || ready >= desired) {
                            readyDeployments++;
                        }
                    }
                }
            } catch (Exception ex) {
                warnings.add("Failed to parse /apis/apps/v1/deployments: " + ex.getMessage());
            }
        } else {
            warnings.add("Deployments API returned HTTP " + deploymentsResp.statusCode());
        }

        String errorMessage = warnings.isEmpty() ? null : String.join(" | ", warnings);
        return new ClusterHealthResponse(
                true,
                errorMessage,
                totalPods,
                runningPods,
                failedPods,
                totalDeployments,
                readyDeployments,
                metricsServerAvailable,
                nodes
        );
    }

    static double parseCpuCores(String raw) {
        if (raw == null || raw.isBlank()) return 0.0;
        Matcher m = QUANTITY_PATTERN.matcher(raw.trim());
        if (!m.matches()) return 0.0;
        double value = Double.parseDouble(m.group(1));
        return switch (m.group(2)) {
            case "n" -> value / 1_000_000_000.0;
            case "u" -> value / 1_000_000.0;
            case "m" -> value / 1_000.0;
            case "" -> value;
            case "k", "K" -> value * 1_000.0;
            default -> value;
        };
    }

    static long parseMemoryBytes(String raw) {
        if (raw == null || raw.isBlank()) return 0L;
        Matcher m = QUANTITY_PATTERN.matcher(raw.trim());
        if (!m.matches()) return 0L;
        double value = Double.parseDouble(m.group(1));
        return switch (m.group(2)) {
            case "Ki" -> Math.round(value * 1024L);
            case "Mi" -> Math.round(value * 1024L * 1024L);
            case "Gi" -> Math.round(value * 1024L * 1024L * 1024L);
            case "Ti" -> Math.round(value * 1024L * 1024L * 1024L * 1024L);
            case "k", "K" -> Math.round(value * 1_000L);
            case "M" -> Math.round(value * 1_000_000L);
            case "G" -> Math.round(value * 1_000_000_000L);
            case "T" -> Math.round(value * 1_000_000_000_000L);
            case "m" -> Math.round(value / 1_000.0);
            default -> Math.round(value);
        };
    }
}
