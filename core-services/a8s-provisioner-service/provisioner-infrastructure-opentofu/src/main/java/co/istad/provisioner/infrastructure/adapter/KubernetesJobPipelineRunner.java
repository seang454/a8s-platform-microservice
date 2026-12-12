package co.istad.provisioner.infrastructure.adapter;

import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.domain.model.ProvisioningExecutionResult;
import co.istad.provisioner.infrastructure.config.ProvisionerProperties;
import co.istad.provisioner.infrastructure.security.ClusterSecretEncryptor;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.fabric8.kubernetes.api.model.ContainerBuilder;
import io.fabric8.kubernetes.api.model.EnvVar;
import io.fabric8.kubernetes.api.model.EnvVarBuilder;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.Secret;
import io.fabric8.kubernetes.api.model.SecretBuilder;
import io.fabric8.kubernetes.api.model.VolumeBuilder;
import io.fabric8.kubernetes.api.model.VolumeMountBuilder;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import io.fabric8.kubernetes.api.model.batch.v1.JobBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class KubernetesJobPipelineRunner {

    static final String OUTPUT_BEGIN_MARKER = "===A8S_JOB_OUTPUT_BEGIN===";
    static final String OUTPUT_END_MARKER = "===A8S_JOB_OUTPUT_END===";

    private final ProvisionerProperties properties;
    private final ClusterSecretEncryptor secretEncryptor;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ProvisioningExecutionResult execute(
            ProvisionedCluster cluster,
            String workspace,
            String action,
            String specJson,
            String sshPrivateKey,
            Map<String, String> secretEnv
    ) {
        return execute(cluster, workspace, action, specJson, sshPrivateKey, secretEnv, null);
    }

    public ProvisioningExecutionResult execute(
            ProvisionedCluster cluster,
            String workspace,
            String action,
            String specJson,
            String sshPrivateKey,
            Map<String, String> secretEnv,
            java.util.function.Consumer<String> logConsumer
    ) {
        try (KubernetesClient client = createClient()) {
            return executeWithClient(client, cluster, workspace, action, specJson, sshPrivateKey, secretEnv, logConsumer);
        } catch (Exception ex) {
            log.error("Kubernetes Job pipeline {} failed for cluster {}: {}", action, cluster.getClusterId(), ex.getMessage(), ex);
            return new ProvisioningExecutionResult(false, workspace, List.of(), "", ex.getMessage());
        }
    }

    KubernetesClient createClient() {
        return new KubernetesClientBuilder().build();
    }

    ProvisioningExecutionResult executeWithClient(
            KubernetesClient client,
            ProvisionedCluster cluster,
            String workspace,
            String action,
            String specJson,
            String sshPrivateKey,
            Map<String, String> secretEnv
    ) throws Exception {
        return executeWithClient(client, cluster, workspace, action, specJson, sshPrivateKey, secretEnv, null);
    }

    ProvisioningExecutionResult executeWithClient(
            KubernetesClient client,
            ProvisionedCluster cluster,
            String workspace,
            String action,
            String specJson,
            String sshPrivateKey,
            Map<String, String> secretEnv,
            java.util.function.Consumer<String> logConsumer
    ) throws Exception {
        String namespace = resolveNamespace();
        String suffix = Long.toString(System.currentTimeMillis(), 36);
        String shortId = cluster.getClusterId().toString().replace("-", "").substring(0, 8).toLowerCase(Locale.ROOT);
        String secretName = "prov-sec-" + shortId + "-" + suffix;
        String jobName = "prov-job-" + shortId + "-" + suffix;

        Map<String, String> resolvedEnv = new LinkedHashMap<>(secretEnv);
        Secret inputSecret = buildInputSecret(namespace, secretName, specJson, sshPrivateKey, resolvedEnv);
        Job job = buildJob(namespace, jobName, secretName, action, resolvedEnv);

        client.secrets().inNamespace(namespace).resource(inputSecret).create();
        try {
            client.batch().v1().jobs().inNamespace(namespace).resource(job).create();
            log.info("Created Kubernetes provisioning Job {}/{} for cluster {} (action={})",
                    namespace, jobName, cluster.getClusterId(), action);

            Job finished = waitForJobCompletion(client, namespace, jobName, logConsumer);
            String rawLogs = fetchJobLogs(client, namespace, jobName);
            ParsedJobOutput parsed = parseJobOutput(rawLogs);

            Integer succeeded = finished.getStatus() != null ? finished.getStatus().getSucceeded() : null;
            if (succeeded == null || succeeded < 1) {
                return new ProvisioningExecutionResult(
                        false,
                        workspace,
                        List.of(),
                        parsed.cleanLogs(),
                        "Kubespray pipeline (KUBERNETES_JOB / " + action + ") failed in job " + namespace + "/" + jobName
                );
            }

            if (!"destroy".equalsIgnoreCase(action)
                    && parsed.sshPrivateKey() != null
                    && !parsed.sshPrivateKey().isBlank()
                    && (cluster.getEncryptedSshPrivateKey() == null || cluster.getEncryptedSshPrivateKey().isBlank())) {
                cluster.setEncryptedSshPrivateKey(secretEncryptor.encrypt(parsed.sshPrivateKey()));
            }

            return new ProvisioningExecutionResult(true, workspace, parsed.nodes(), parsed.cleanLogs(), null);
        } finally {
            try {
                client.secrets().inNamespace(namespace).withName(secretName).delete();
            } catch (Exception cleanupEx) {
                log.warn("Failed to delete temporary Secret {}/{}: {}", namespace, secretName, cleanupEx.getMessage());
            }
        }
    }

    Secret buildInputSecret(
            String namespace,
            String secretName,
            String specJson,
            String sshPrivateKey,
            Map<String, String> envOut
    ) throws Exception {
        Map<String, String> b64Data = new LinkedHashMap<>();
        b64Data.put("cluster-spec.json", encodeB64(specJson));
        if (sshPrivateKey != null && !sshPrivateKey.isBlank()) {
            b64Data.put("id_ed25519", encodeB64(sshPrivateKey));
        }

        List<String> fileKeys = new ArrayList<>();
        for (Map.Entry<String, String> entry : envOut.entrySet()) {
            if (isFileCredentialKey(entry.getKey()) && entry.getValue() != null) {
                Path p = Path.of(entry.getValue());
                if (Files.isRegularFile(p)) {
                    String secretKey = "cred-" + entry.getKey().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "-");
                    b64Data.put(secretKey, Base64.getEncoder().encodeToString(Files.readAllBytes(p)));
                    entry.setValue("/secrets/" + secretKey);
                    fileKeys.add(entry.getKey());
                }
            }
        }
        if (!fileKeys.isEmpty()) {
            log.debug("Mounted {} file credential(s) into Kubernetes Job Secret {}", fileKeys.size(), secretName);
        }

        return new SecretBuilder()
                .withNewMetadata()
                    .withName(secretName)
                    .withNamespace(namespace)
                    .addToLabels("app.kubernetes.io/managed-by", "a8s-provisioner-service")
                .endMetadata()
                .withData(b64Data)
                .build();
    }

    Job buildJob(
            String namespace,
            String jobName,
            String secretName,
            String action,
            Map<String, String> envVars
    ) {
        List<EnvVar> containerEnv = new ArrayList<>();
        containerEnv.add(new EnvVarBuilder().withName("A8S_EMIT_JOB_OUTPUT").withValue("true").build());
        for (Map.Entry<String, String> entry : envVars.entrySet()) {
            containerEnv.add(new EnvVarBuilder().withName(entry.getKey()).withValue(entry.getValue()).build());
        }

        String safeAction = action.replaceAll("[^a-zA-Z0-9_-]", "");
        String shellCmd = "mkdir -p /workspace/run && "
                + "cp /workspace/run-inputs/cluster-spec.json /workspace/run/cluster-spec.json && "
                + "if [ -f /workspace/run-inputs/id_ed25519 ]; then cp /workspace/run-inputs/id_ed25519 /workspace/run/id_ed25519 && chmod 600 /workspace/run/id_ed25519; fi && "
                + "/workspace/terraform/k8s_infrastructure/scripts/provision-cluster.sh "
                + "--action '" + safeAction + "' "
                + "--spec /workspace/run/cluster-spec.json "
                + "--run-dir /workspace/run";

        var podSpecBuilder = new io.fabric8.kubernetes.api.model.PodSpecBuilder()
                .withRestartPolicy("Never")
                .withContainers(new ContainerBuilder()
                        .withName("kubespray-runner")
                        .withImage(properties.getKubesprayDockerImage())
                        .withImagePullPolicy(properties.getKubernetesJobImagePullPolicy())
                        .withCommand("/bin/bash", "-c", shellCmd)
                        .withEnv(containerEnv)
                        .withVolumeMounts(
                                new VolumeMountBuilder().withName("run-dir").withMountPath("/workspace/run").build(),
                                new VolumeMountBuilder().withName("run-inputs").withMountPath("/workspace/run-inputs").withReadOnly(true).build(),
                                new VolumeMountBuilder().withName("secrets").withMountPath("/secrets").withReadOnly(true).build()
                        )
                        .build())
                .withVolumes(
                        new VolumeBuilder().withName("run-dir").withNewEmptyDir().endEmptyDir().build(),
                        new VolumeBuilder().withName("run-inputs").withNewSecret().withSecretName(secretName).endSecret().build(),
                        new VolumeBuilder().withName("secrets").withNewSecret().withSecretName(secretName).endSecret().build()
                );

        if (properties.getKubernetesJobServiceAccount() != null && !properties.getKubernetesJobServiceAccount().isBlank()) {
            podSpecBuilder.withServiceAccountName(properties.getKubernetesJobServiceAccount().trim());
        }

        return new JobBuilder()
                .withNewMetadata()
                    .withName(jobName)
                    .withNamespace(namespace)
                    .addToLabels("app.kubernetes.io/managed-by", "a8s-provisioner-service")
                .endMetadata()
                .withNewSpec()
                    .withBackoffLimit(0)
                    .withTtlSecondsAfterFinished(Math.max(60, properties.getKubernetesJobTtlSeconds()))
                    .withNewTemplate()
                        .withNewMetadata()
                            .addToLabels("job-name", jobName)
                        .endMetadata()
                        .withSpec(podSpecBuilder.build())
                    .endTemplate()
                .endSpec()
                .build();
    }

    private Job waitForJobCompletion(
            KubernetesClient client,
            String namespace,
            String jobName,
            java.util.function.Consumer<String> logConsumer
    ) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofMinutes(Math.max(1, properties.getKubernetesJobTimeoutMinutes())));
        int lastLen = -1;
        while (Instant.now().isBefore(deadline)) {
            if (logConsumer != null) {
                String liveRaw = fetchJobLogs(client, namespace, jobName);
                if (liveRaw != null && liveRaw.length() > lastLen && !liveRaw.isBlank()) {
                    lastLen = liveRaw.length();
                    String clean = parseJobOutput(liveRaw).cleanLogs();
                    if (!clean.isBlank()) {
                        logConsumer.accept(clean);
                    }
                }
            }
            Job current = client.batch().v1().jobs().inNamespace(namespace).withName(jobName).get();
            if (current != null && current.getStatus() != null) {
                Integer succeeded = current.getStatus().getSucceeded();
                Integer failed = current.getStatus().getFailed();
                if ((succeeded != null && succeeded >= 1) || (failed != null && failed >= 1)) {
                    return current;
                }
            }
            Thread.sleep(3000L);
        }
        throw new IllegalStateException("Timed out waiting for Kubernetes Job " + namespace + "/" + jobName);
    }

    private String fetchJobLogs(KubernetesClient client, String namespace, String jobName) {
        List<Pod> pods = client.pods().inNamespace(namespace).withLabel("job-name", jobName).list().getItems();
        if (pods.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Pod pod : pods) {
            try {
                String podLog = client.pods().inNamespace(namespace).withName(pod.getMetadata().getName()).getLog();
                if (podLog != null) sb.append(podLog);
            } catch (Exception ex) {
                log.warn("Could not read logs for pod {}: {}", pod.getMetadata().getName(), ex.getMessage());
            }
        }
        return sb.toString();
    }

    ParsedJobOutput parseJobOutput(String rawLogs) {
        if (rawLogs == null || rawLogs.isBlank()) {
            return new ParsedJobOutput("", List.of(), null);
        }
        int start = rawLogs.indexOf(OUTPUT_BEGIN_MARKER);
        int end = rawLogs.indexOf(OUTPUT_END_MARKER);
        if (start < 0 || end <= start) {
            return new ParsedJobOutput(rawLogs, List.of(), null);
        }
        String jsonPayload = rawLogs.substring(start + OUTPUT_BEGIN_MARKER.length(), end).trim();
        String cleanLogs = (rawLogs.substring(0, start) + rawLogs.substring(end + OUTPUT_END_MARKER.length())).trim();
        try {
            JsonNode root = objectMapper.readTree(jsonPayload);
            List<Map<String, Object>> nodes = root.has("nodes")
                    ? objectMapper.convertValue(root.get("nodes"), new TypeReference<>() {})
                    : List.of();
            String sshKey = root.hasNonNull("sshPrivateKey") ? root.get("sshPrivateKey").asText() : null;
            return new ParsedJobOutput(cleanLogs, nodes, sshKey);
        } catch (Exception ex) {
            log.warn("Failed to parse Kubernetes Job output marker JSON: {}", ex.getMessage());
            return new ParsedJobOutput(cleanLogs, List.of(), null);
        }
    }

    private String resolveNamespace() {
        String ns = properties.getKubernetesJobNamespace();
        return (ns != null && !ns.isBlank()) ? ns.trim() : "a8s-provisioner";
    }

    private boolean isFileCredentialKey(String key) {
        return "GOOGLE_APPLICATION_CREDENTIALS".equals(key)
                || key.endsWith("_KEY_PATH")
                || key.endsWith("_CREDENTIALS_FILE");
    }

    private String encodeB64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    record ParsedJobOutput(String cleanLogs, List<Map<String, Object>> nodes, String sshPrivateKey) {}
}
