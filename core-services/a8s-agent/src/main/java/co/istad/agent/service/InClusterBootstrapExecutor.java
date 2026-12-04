package co.istad.agent.service;

import io.fabric8.kubernetes.api.model.ConfigMap;
import io.fabric8.kubernetes.api.model.ConfigMapBuilder;
import io.fabric8.kubernetes.api.model.Namespace;
import io.fabric8.kubernetes.api.model.NamespaceBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Service
@Slf4j
public class InClusterBootstrapExecutor {

    public String detectKubernetesVersion() {
        try (KubernetesClient client = new KubernetesClientBuilder().build()) {
            var version = client.getKubernetesVersion();
            return version != null ? version.getGitVersion() : "unknown";
        } catch (Exception ex) {
            log.warn("Could not detect Kubernetes version: {}", ex.getMessage());
            return "unknown";
        }
    }

    public boolean executeBootstrap(Map<String, Object> command, Consumer<String> logger) {
        String clusterId = String.valueOf(command.getOrDefault("clusterId", ""));
        String clusterName = String.valueOf(command.getOrDefault("clusterName", ""));
        String workspaceId = String.valueOf(command.getOrDefault("workspaceId", ""));
        String environment = String.valueOf(command.getOrDefault("environment", "PRODUCTION"));
        String provider = String.valueOf(command.getOrDefault("provider", "CUSTOM"));
        String ingressDomain = String.valueOf(command.getOrDefault("defaultIngressDomain", "seang.shop"));
        String storageProvider = String.valueOf(command.getOrDefault("storageProvider", "LOCAL_STORAGE"));

        try (KubernetesClient client = new KubernetesClientBuilder().build()) {
            logger.accept("Connected to Kubernetes API (" + client.getMasterUrl() + ")");

            int nodeCount = client.nodes().list().getItems().size();
            logger.accept("Preflight check passed: " + nodeCount + " node(s) detected");

            ensureNamespace(client, "a8s-system", logger);
            ensureNamespace(client, "databases", logger);
            ensureNamespace(client, "cnpg-system", logger);

            Map<String, String> identityData = new LinkedHashMap<>();
            identityData.put("CLUSTER_ID", clusterId);
            identityData.put("CLUSTER_NAME", clusterName);
            identityData.put("WORKSPACE_ID", workspaceId);
            identityData.put("ENVIRONMENT", environment);
            identityData.put("PROVIDER", provider);
            identityData.put("DEFAULT_INGRESS_DOMAIN", ingressDomain);
            identityData.put("STORAGE_PROVIDER", storageProvider);

            ConfigMap identityCm = new ConfigMapBuilder()
                    .withNewMetadata()
                    .withName("a8s-cluster-identity")
                    .withNamespace("a8s-system")
                    .addToLabels("app.kubernetes.io/part-of", "a8s-platform")
                    .endMetadata()
                    .withData(identityData)
                    .build();
            client.configMaps().inNamespace("a8s-system").resource(identityCm).serverSideApply();
            logger.accept("Injected a8s-cluster-identity ConfigMap into a8s-system");

            // Provision storage based on user selection
            logger.accept("Provisioning storage: " + storageProvider);
            if ("LONGHORN".equalsIgnoreCase(storageProvider)) {
                deployLonghornInAgent(client, ingressDomain, logger);
            } else {
                deployLocalPathProvisionerInAgent(client, logger);
            }

            int storageClasses = client.storage().v1().storageClasses().list().getItems().size();
            logger.accept("Storage check: " + storageClasses + " StorageClass(es) available");

            int ingressClasses = client.network().v1().ingressClasses().list().getItems().size();
            logger.accept("Ingress check: " + ingressClasses + " IngressClass(es) available for *." + ingressDomain);

            logger.accept("Idempotent bootstrap finished for cluster '" + clusterName + "'");
            return true;
        } catch (Exception ex) {
            log.error("In-cluster bootstrap failed: {}", ex.getMessage(), ex);
            logger.accept("Bootstrap error: " + ex.getMessage());
            return false;
        }
    }

    public boolean executeTeardown(Consumer<String> logger) {
        try (KubernetesClient client = new KubernetesClientBuilder().build()) {
            logger.accept("Starting teardown of A8S bootstrapped resources...");
            deleteNamespaceIfExists(client, "databases", logger);
            deleteNamespaceIfExists(client, "cnpg-system", logger);
            deleteNamespaceIfExists(client, "monitoring", logger);
            deleteNamespaceIfExists(client, "cert-manager", logger);

            try { client.network().v1().ingressClasses().withName("traefik").delete(); } catch (Exception ignored) {}
            try { client.storage().v1().storageClasses().withName("a8s-local-storage").delete(); } catch (Exception ignored) {}

            // Clean up Longhorn or local-path-storage if provisioned
            if (client.namespaces().withName("longhorn-system").get() != null) {
                try {
                    var setting = client.genericKubernetesResources("longhorn.io/v1beta2", "Setting")
                            .inNamespace("longhorn-system")
                            .withName("deleting-confirmation-flag")
                            .get();
                    if (setting != null) {
                        setting.getAdditionalProperties().put("value", "true");
                        client.genericKubernetesResources("longhorn.io/v1beta2", "Setting")
                                .inNamespace("longhorn-system")
                                .resource(setting)
                                .serverSideApply();
                    }
                } catch (Exception ignored) {}
                try { client.storage().v1().storageClasses().withName("longhorn").delete(); } catch (Exception ignored) {}
                try { client.storage().v1().storageClasses().withName("longhorn-static").delete(); } catch (Exception ignored) {}
                try { client.storage().v1().csiDrivers().withName("driver.longhorn.io").delete(); } catch (Exception ignored) {}
                deleteNamespaceIfExists(client, "longhorn-system", logger);
                try { client.rbac().clusterRoleBindings().withName("longhorn-bind").delete(); } catch (Exception ignored) {}
                try { client.rbac().clusterRoles().withName("longhorn-role").delete(); } catch (Exception ignored) {}
            }
            if (client.namespaces().withName("local-path-storage").get() != null) {
                deleteNamespaceIfExists(client, "local-path-storage", logger);
                try { client.storage().v1().storageClasses().withName("local-path").delete(); } catch (Exception ignored) {}
                try { client.rbac().clusterRoleBindings().withName("local-path-provisioner-bind").delete(); } catch (Exception ignored) {}
                try { client.rbac().clusterRoles().withName("local-path-provisioner-role").delete(); } catch (Exception ignored) {}
            }

            for (String crb : java.util.List.of("traefik-ingress-controller", "cnpg-manager", "percona-server-mongodb-operator",
                    "percona-xtradb-cluster-operator", "redis-operator", "k8ssandra-operator", "cass-operator",
                    "cert-manager", "kube-state-metrics", "a8s-prometheus")) {
                try {
                    if (client.rbac().clusterRoleBindings().withName(crb).get() != null) {
                        client.rbac().clusterRoleBindings().withName(crb).delete();
                        logger.accept("Deleted ClusterRoleBinding '" + crb + "'");
                    }
                } catch (Exception ignored) {}
            }

            for (String cr : java.util.List.of("traefik-ingress-controller", "cnpg-manager", "percona-server-mongodb-operator",
                    "percona-xtradb-cluster-operator", "redis-operator", "k8ssandra-operator", "cass-operator",
                    "cert-manager", "kube-state-metrics", "a8s-prometheus")) {
                try {
                    if (client.rbac().clusterRoles().withName(cr).get() != null) {
                        client.rbac().clusterRoles().withName(cr).delete();
                        logger.accept("Deleted ClusterRole '" + cr + "'");
                    }
                } catch (Exception ignored) {}
            }

            for (String crd : java.util.List.of("clusters.postgresql.cnpg.io", "perconaservermongodbs.psmdb.percona.com",
                    "redises.redis.opstreelabs.in", "redises.redis.redis.opstreelabs.in", "redisclusters.redis.redis.opstreelabs.in",
                    "redisreplications.redis.redis.opstreelabs.in", "redissentinels.redis.redis.opstreelabs.in",
                    "perconaxtradbclusters.pxc.percona.com", "k8ssandraclusters.k8ssandra.io",
                    "cassandradatacenters.cassandra.datastax.com", "certificates.cert-manager.io")) {
                try {
                    if (client.apiextensions().v1().customResourceDefinitions().withName(crd).get() != null) {
                        client.apiextensions().v1().customResourceDefinitions().withName(crd).delete();
                        logger.accept("Deleted CustomResourceDefinition '" + crd + "'");
                    }
                } catch (Exception ignored) {}
            }

            deleteNamespaceIfExists(client, "a8s-system", logger);

            for (String crb : java.util.List.of("a8s-agent-rolebinding", "a8s-agent-cluster-admin")) {
                try {
                    if (client.rbac().clusterRoleBindings().withName(crb).get() != null) {
                        client.rbac().clusterRoleBindings().withName(crb).delete();
                        logger.accept("Deleted ClusterRoleBinding '" + crb + "'");
                    }
                } catch (Exception ignored) {}
            }
            try {
                if (client.rbac().clusterRoles().withName("a8s-agent-role").get() != null) {
                    client.rbac().clusterRoles().withName("a8s-agent-role").delete();
                    logger.accept("Deleted ClusterRole 'a8s-agent-role'");
                }
            } catch (Exception ignored) {}
            logger.accept("Teardown complete.");
            return true;
        } catch (Exception ex) {
            log.error("In-cluster teardown failed: {}", ex.getMessage(), ex);
            logger.accept("Teardown error: " + ex.getMessage());
            return false;
        }
    }

    private void deleteNamespaceIfExists(KubernetesClient client, String name, Consumer<String> logger) {
        if (client.namespaces().withName(name).get() != null) {
            client.namespaces().withName(name).delete();
            logger.accept("Deleted namespace '" + name + "'");
        }
    }

    private void ensureNamespace(KubernetesClient client, String name, Consumer<String> logger) {
        Namespace existing = client.namespaces().withName(name).get();
        if (existing == null) {
            Namespace ns = new NamespaceBuilder()
                    .withNewMetadata()
                    .withName(name)
                    .addToLabels("app.kubernetes.io/part-of", "a8s-platform")
                    .endMetadata()
                    .build();
            client.namespaces().resource(ns).serverSideApply();
            logger.accept("Created namespace '" + name + "'");
        } else {
            logger.accept("Verified namespace '" + name + "' exists");
        }
    }

    /**
     * Ensures the 'helm' binary is available inside the agent pod (Linux).
     * If not found, downloads and installs it via the official get-helm-3 script.
     */
    private void ensureHelmInPod(Consumer<String> logger) throws Exception {
        // Check if helm is already installed
        try {
            ProcessBuilder pb = new ProcessBuilder("helm", "version", "--short");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            int code = p.waitFor();
            if (code == 0) {
                logger.accept("Helm is available: " + out);
                return;
            }
        } catch (Exception ignored) {}

        // Not installed — download and install via official script
        logger.accept("Helm not found. Installing Helm via get-helm-3 script...");
        String[] installScript = {
                "/bin/sh", "-c",
                "curl -fsSL https://raw.githubusercontent.com/helm/helm/main/scripts/get-helm-3 | bash"
        };
        ProcessBuilder pb = new ProcessBuilder(installScript);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int code = p.waitFor();
        if (!output.isBlank()) logger.accept("[helm-install] " + output.trim());
        if (code != 0) {
            throw new IllegalStateException("Failed to install Helm (exit " + code + "): " + output);
        }
        logger.accept("Helm installed successfully.");
    }

    /**
     * Runs a helm command inside the agent pod, logging all output.
     */
    private void runHelmInPod(List<String> cmd, Consumer<String> logger) throws Exception {
        logger.accept("Running: " + String.join(" ", cmd));
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        int code = p.waitFor();
        if (!output.isBlank()) logger.accept("[helm] " + output);
        if (code != 0) {
            throw new IllegalStateException("Helm command failed (exit " + code + "): " + String.join(" ", cmd) + "\n" + output);
        }
    }

    private void deployLonghornInAgent(KubernetesClient client, String ingressDomain, Consumer<String> logger) {
        try {
            ensureNamespace(client, "longhorn-system", logger);

            // Step 1: Ensure helm is installed in this pod
            ensureHelmInPod(logger);

            // Step 2: Add Longhorn helm repo
            runHelmInPod(List.of("helm", "repo", "add", "longhorn", "https://charts.longhorn.io"), logger);

            // Step 3: Update helm repos
            runHelmInPod(List.of("helm", "repo", "update"), logger);

            // Step 4: Install (or upgrade) Longhorn v1.13.0
            logger.accept("Installing Longhorn v1.13.0 via Helm (this may take a few minutes)...");
            runHelmInPod(List.of(
                    "helm", "upgrade", "--install", "longhorn", "longhorn/longhorn",
                    "--namespace", "longhorn-system",
                    "--create-namespace",
                    "--version", "1.13.0",
                    "--wait",
                    "--timeout", "10m"
            ), logger);
            logger.accept("Longhorn v1.13.0 installed successfully via Helm.");

            // Step 5: Set 'longhorn' as default StorageClass
            for (int i = 0; i < 30; i++) {
                var sc = client.storage().v1().storageClasses().withName("longhorn").get();
                if (sc != null) {
                    if (sc.getMetadata().getAnnotations() == null) {
                        sc.getMetadata().setAnnotations(new java.util.LinkedHashMap<>());
                    }
                    sc.getMetadata().getAnnotations().put("storageclass.kubernetes.io/is-default-class", "true");
                    client.storage().v1().storageClasses().resource(sc).serverSideApply();
                    logger.accept("Set 'longhorn' as default StorageClass.");
                    break;
                }
                Thread.sleep(2000);
            }

        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            logger.accept("Longhorn deployment interrupted.");
        } catch (Exception ex) {
            log.error("Failed to deploy Longhorn in agent mode: {}", ex.getMessage(), ex);
            logger.accept("Failed to deploy Longhorn: " + ex.getMessage());
        }
    }

    private void deployLocalPathProvisionerInAgent(KubernetesClient client, Consumer<String> logger) {
        final String LOCAL_PATH_URL = "https://raw.githubusercontent.com/rancher/local-path-provisioner/v0.0.30/deploy/local-path-storage.yaml";
        try {
            logger.accept("Downloading local-path-provisioner v0.0.30...");
            try (InputStream is = URI.create(LOCAL_PATH_URL).toURL().openStream()) {
                client.load(is).serverSideApply();
            }
            logger.accept("Deployed local-path-provisioner successfully.");
        } catch (Exception ex) {
            logger.accept("Local-path-provisioner deployment skipped (may already exist): " + ex.getMessage());
        }
    }
}
