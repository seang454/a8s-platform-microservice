package co.istad.provisioner.infrastructure.adapter;

import co.istad.provisioner.domain.enums.DriverType;
import co.istad.provisioner.domain.model.ClusterNodePlan;
import co.istad.provisioner.domain.model.InfraProvider;
import co.istad.provisioner.domain.model.InfraRegion;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.domain.model.ProvisioningExecutionResult;
import co.istad.provisioner.infrastructure.config.ProvisionerProperties;
import co.istad.provisioner.infrastructure.security.ClusterSecretEncryptor;
import co.istad.provisioner.service.port.output.InfrastructureProvisionerPort;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Multi-Tenant Single & Hybrid (Unlimited Cloud + On-Premise Data Center)
 * OpenTofu + Ansible WireGuard + Kubespray Pipeline Adapter.
 *
 * Supports:
 * - DOCKER mode         (Windows dev with Docker Desktop, no host Python/WSL required)
 * - NATIVE mode         (Linux / Kubernetes pod with Java 21 + tofu + Python 3.11 + Ansible)
 * - WSL mode            (Windows dev with WSL ~/kubespray-venv)
 * - KUBERNETES_JOB mode (Spawns isolated per-cluster Kubernetes Job Pods running a8s-kubespray-runner)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class KubesprayPipelineProvisionerAdapter implements InfrastructureProvisionerPort {

    private final ProvisionerProperties properties;
    private final ClusterSecretEncryptor secretEncryptor;
    private final Environment environment;
    private final KubernetesJobPipelineRunner kubernetesJobPipelineRunner;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public DriverType supportedDriver() {
        return DriverType.OPENTOFU;
    }

    @Override
    public ProvisioningExecutionResult provision(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars
    ) {
        return runPipeline(provider, cluster, inputVars, "apply", null);
    }

    @Override
    public ProvisioningExecutionResult provision(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars,
            Consumer<String> logConsumer
    ) {
        return runPipeline(provider, cluster, inputVars, "apply", logConsumer);
    }

    @Override
    public ProvisioningExecutionResult scale(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars
    ) {
        return runPipeline(provider, cluster, inputVars, "scale", null);
    }

    @Override
    public ProvisioningExecutionResult scale(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars,
            Consumer<String> logConsumer
    ) {
        return runPipeline(provider, cluster, inputVars, "scale", logConsumer);
    }

    @Override
    public ProvisioningExecutionResult destroy(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars
    ) {
        return runPipeline(provider, cluster, inputVars, "destroy", null);
    }

    @Override
    public ProvisioningExecutionResult destroy(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars,
            Consumer<String> logConsumer
    ) {
        return runPipeline(provider, cluster, inputVars, "destroy", logConsumer);
    }

    private ProvisioningExecutionResult runPipeline(
            InfraProvider provider,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars,
            String action,
            Consumer<String> logConsumer
    ) {
        String workspace = cluster.getTfStateWorkspace() != null
                ? cluster.getTfStateWorkspace()
                : "cluster-" + cluster.getClusterId();

        String mode = properties.getAnsibleRunnerMode() != null
                ? properties.getAnsibleRunnerMode().trim().toUpperCase(Locale.ROOT)
                : "DOCKER";

        try {
            Map<String, String> secretEnv = resolveAllSecrets(provider, inputVars);
            injectBackendAndBackupEnv(secretEnv);

            if ("KUBERNETES_JOB".equals(mode)) {
                String specJson = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(inputVars);
                String sshPrivateKey = (cluster.getEncryptedSshPrivateKey() != null && !cluster.getEncryptedSshPrivateKey().isBlank())
                        ? secretEncryptor.decrypt(cluster.getEncryptedSshPrivateKey())
                        : null;
                return kubernetesJobPipelineRunner.execute(cluster, workspace, action, specJson, sshPrivateKey, secretEnv, logConsumer);
            }

            if (properties.getKubesprayRepoDir() == null || properties.getKubesprayRepoDir().isBlank()) {
                return new ProvisioningExecutionResult(false, workspace, List.of(), "",
                        "a8s.provisioner.kubespray-repo-dir is not configured.");
            }
            Path repoDir = Path.of(properties.getKubesprayRepoDir()).toAbsolutePath();
            Path scriptPath = repoDir.resolve("k8s_infrastructure/scripts/provision-cluster.sh");
            if (!Files.exists(scriptPath)) {
                return new ProvisioningExecutionResult(false, workspace, List.of(), "",
                        "provision-cluster.sh not found at: " + scriptPath);
            }

            Path runDir = Path.of(properties.getWorkDir(), workspace).toAbsolutePath();
            Files.createDirectories(runDir);
            Path specFile = runDir.resolve("cluster-spec.json");
            Files.writeString(specFile, objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(inputVars), StandardCharsets.UTF_8);

            // Restore encrypted per-cluster SSH private key from DB if pod restarted / workDir was wiped
            Path sshKeyFile = runDir.resolve("id_ed25519");
            if (!Files.exists(sshKeyFile) && cluster.getEncryptedSshPrivateKey() != null && !cluster.getEncryptedSshPrivateKey().isBlank()) {
                Files.writeString(sshKeyFile, secretEncryptor.decrypt(cluster.getEncryptedSshPrivateKey()), StandardCharsets.UTF_8);
            }

            ProcessBuilder pb = switch (mode) {
                case "NATIVE" -> buildNativeCommand(scriptPath, specFile, runDir, action, secretEnv);
                case "WSL" -> buildWslCommand(repoDir, runDir, action, secretEnv);
                default -> buildDockerCommand(repoDir, runDir, action, secretEnv);
            };
            pb.redirectErrorStream(true);

            Process process = pb.start();
            StringBuilder outputBuffer = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    outputBuffer.append(line).append('\n');
                    if (logConsumer != null) {
                        logConsumer.accept(outputBuffer.toString());
                    }
                }
            }
            int exitCode = process.waitFor();
            String output = outputBuffer.toString();

            if (exitCode != 0) {
                return new ProvisioningExecutionResult(false, workspace, List.of(), output,
                        "Kubespray pipeline (" + mode + " / " + action + ") failed with exit code " + exitCode);
            }

            List<Map<String, Object>> nodes = List.of();
            if (!"destroy".equalsIgnoreCase(action)) {
                Path mergedNodesFile = runDir.resolve("merged_nodes.json");
                if (Files.exists(mergedNodesFile)) {
                    nodes = objectMapper.readValue(Files.readString(mergedNodesFile, StandardCharsets.UTF_8), new TypeReference<>() {});
                }
                if (Files.exists(sshKeyFile) && (cluster.getEncryptedSshPrivateKey() == null || cluster.getEncryptedSshPrivateKey().isBlank())) {
                    cluster.setEncryptedSshPrivateKey(secretEncryptor.encrypt(Files.readString(sshKeyFile, StandardCharsets.UTF_8)));
                }
            }
            return new ProvisioningExecutionResult(true, workspace, nodes, output, null);
        } catch (Exception ex) {
            log.error("Kubespray pipeline {} failed for cluster {}: {}", action, cluster.getClusterId(), ex.getMessage(), ex);
            return new ProvisioningExecutionResult(false, workspace, List.of(), "", ex.getMessage());
        }
    }

    private ProcessBuilder buildDockerCommand(Path repoDir, Path runDir, String action, Map<String, String> secretEnv) {
        List<String> cmd = new ArrayList<>();
        cmd.add("docker");
        cmd.add("run");
        cmd.add("--rm");
        cmd.add("-v");
        cmd.add(repoDir + ":/workspace/terraform");
        cmd.add("-v");
        cmd.add(runDir + ":/workspace/run");

        for (Map.Entry<String, String> entry : secretEnv.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            if (isFileCredentialKey(key) && Files.isRegularFile(Path.of(val))) {
                String containerPath = "/secrets/" + Path.of(val).getFileName();
                cmd.add("-v");
                cmd.add(Path.of(val).toAbsolutePath() + ":" + containerPath + ":ro");
                cmd.add("-e");
                cmd.add(key + "=" + containerPath);
            } else {
                cmd.add("-e");
                cmd.add(key + "=" + val);
            }
        }

        cmd.add(properties.getKubesprayDockerImage());
        cmd.add("/workspace/terraform/k8s_infrastructure/scripts/provision-cluster.sh");
        cmd.add("--action");
        cmd.add(action);
        cmd.add("--spec");
        cmd.add("/workspace/run/cluster-spec.json");
        cmd.add("--run-dir");
        cmd.add("/workspace/run");

        return new ProcessBuilder(cmd);
    }

    private ProcessBuilder buildNativeCommand(Path scriptPath, Path specFile, Path runDir, String action, Map<String, String> secretEnv) {
        ProcessBuilder pb = new ProcessBuilder(
                "bash",
                scriptPath.toString(),
                "--action", action,
                "--spec", specFile.toString(),
                "--run-dir", runDir.toString()
        );
        pb.environment().putAll(secretEnv);
        return pb;
    }

    private ProcessBuilder buildWslCommand(Path repoDir, Path runDir, String action, Map<String, String> secretEnv) {
        String wslRepo = toWslPath(repoDir);
        String wslRun = toWslPath(runDir);
        StringBuilder envExports = new StringBuilder();
        for (Map.Entry<String, String> entry : secretEnv.entrySet()) {
            String val = isFileCredentialKey(entry.getKey()) && Files.isRegularFile(Path.of(entry.getValue()))
                    ? toWslPath(Path.of(entry.getValue()))
                    : entry.getValue();
            envExports.append("export ").append(entry.getKey()).append("='").append(val.replace("'", "'\"'\"'")).append("'; ");
        }
        String bashCmd = envExports
                + "export PATH=\"$HOME/kubespray-venv/bin:$PATH\"; "
                + "bash '" + wslRepo + "/k8s_infrastructure/scripts/provision-cluster.sh'"
                + " --action '" + action + "'"
                + " --spec '" + wslRun + "/cluster-spec.json'"
                + " --run-dir '" + wslRun + "'";
        return new ProcessBuilder("wsl.exe", "-e", "bash", "-lc", bashCmd);
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> resolveAllSecrets(InfraProvider provider, Map<String, Object> inputVars) {
        Set<String> keys = new LinkedHashSet<>();
        addSecretKeys(keys, provider.getCredentialsSecretRef());

        Object placementsObj = inputVars.get("placements");
        if (placementsObj instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    Object ref = map.get("credentials_secret_ref");
                    if (ref != null) {
                        addSecretKeys(keys, String.valueOf(ref));
                    }
                }
            }
        }
        keys.add("GOOGLE_PROJECT");
        keys.add("PROXMOX_VE_ENDPOINT");

        Map<String, String> resolved = new LinkedHashMap<>();
        for (String key : keys) {
            String val = environment.getProperty(key);
            if (val != null && !val.isBlank()) {
                resolved.put(key, val);
            }
        }
        return resolved;
    }

    private void injectBackendAndBackupEnv(Map<String, String> env) {
        if (properties.getTfBackendType() != null && !properties.getTfBackendType().isBlank()) {
            env.put("A8S_TF_BACKEND_TYPE", properties.getTfBackendType());
        }
        if (properties.getTfBackendGcsBucket() != null && !properties.getTfBackendGcsBucket().isBlank()) {
            env.put("A8S_TF_BACKEND_GCS_BUCKET", properties.getTfBackendGcsBucket());
        }
        if (properties.getTfBackendPgConnStr() != null && !properties.getTfBackendPgConnStr().isBlank()) {
            env.put("A8S_TF_BACKEND_PG_CONN_STR", properties.getTfBackendPgConnStr());
        }
        if (properties.getEtcdS3Bucket() != null && !properties.getEtcdS3Bucket().isBlank()) {
            env.put("A8S_ETCD_S3_BUCKET", properties.getEtcdS3Bucket());
        }
        if (properties.getEtcdS3Endpoint() != null && !properties.getEtcdS3Endpoint().isBlank()) {
            env.put("A8S_ETCD_S3_ENDPOINT", properties.getEtcdS3Endpoint());
        }
        if (properties.getEtcdS3AccessKey() != null && !properties.getEtcdS3AccessKey().isBlank()) {
            env.put("A8S_ETCD_S3_ACCESS_KEY", properties.getEtcdS3AccessKey());
        }
        if (properties.getEtcdS3SecretKey() != null && !properties.getEtcdS3SecretKey().isBlank()) {
            env.put("A8S_ETCD_S3_SECRET_KEY", properties.getEtcdS3SecretKey());
        }
    }

    private void addSecretKeys(Set<String> target, String rawRef) {
        if (rawRef == null || rawRef.isBlank()) return;
        for (String k : rawRef.split(",")) {
            String trimmed = k.trim();
            if (!trimmed.isEmpty()) target.add(trimmed);
        }
    }

    private boolean isFileCredentialKey(String key) {
        return "GOOGLE_APPLICATION_CREDENTIALS".equals(key)
                || key.endsWith("_KEY_PATH")
                || key.endsWith("_CREDENTIALS_FILE");
    }

    private String toWslPath(Path path) {
        String s = path.toAbsolutePath().toString().replace("\\", "/");
        if (s.length() >= 2 && s.charAt(1) == ':') {
            return "/mnt/" + Character.toLowerCase(s.charAt(0)) + s.substring(2);
        }
        return s;
    }
}
