package co.istad.agent.service;

import io.fabric8.kubernetes.api.model.ConfigMap;
import io.fabric8.kubernetes.api.model.ConfigMapBuilder;
import io.fabric8.kubernetes.api.model.Namespace;
import io.fabric8.kubernetes.api.model.NamespaceBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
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
            if (client.rbac().clusterRoleBindings().withName("a8s-agent-cluster-admin").get() != null) {
                client.rbac().clusterRoleBindings().withName("a8s-agent-cluster-admin").delete();
                logger.accept("Deleted ClusterRoleBinding 'a8s-agent-cluster-admin'");
            }
            deleteNamespaceIfExists(client, "a8s-system", logger);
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
}
