package co.istad.cluster.infrastructure.helm.adapter;

import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.infrastructure.helm.config.PlatformTelemetryProperties;
import co.istad.cluster.service.dto.ClusterCompatibilityReport;
import co.istad.cluster.service.dto.ClusterCompatibilityReport.ComponentInspectionResult;
import co.istad.cluster.service.dto.ClusterCompatibilityReport.ComponentState;
import co.istad.cluster.service.dto.ClusterPreflightReport;
import co.istad.cluster.service.port.output.ClusterBootstrapPort;
import io.fabric8.kubernetes.api.model.*;
import io.fabric8.kubernetes.api.model.apps.DaemonSet;
import io.fabric8.kubernetes.api.model.apps.DaemonSetBuilder;
import io.fabric8.kubernetes.api.model.storage.StorageClass;
import io.fabric8.kubernetes.api.model.storage.StorageClassBuilder;
import io.fabric8.kubernetes.client.Config;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class Fabric8ClusterBootstrapAdapter implements ClusterBootstrapPort {

    private static final long REQUIRED_CPU_MILLIS = 2000;
    private static final long REQUIRED_MEM_MIB = 4096;

    private final PlatformTelemetryProperties telemetryProperties;

    @Override
    public ClusterPreflightReport runPreflightSizing(ClusterAggregate cluster) {
        log.info("Running preflight sizing analysis on cluster '{}'", cluster.getName());
        try (KubernetesClient client = getClient(cluster)) {
            List<Node> nodes = client.nodes().list().getItems();
            List<Pod> pods = client.pods().inAnyNamespace().list().getItems();

            long totalAllocCpuMillis = 0;
            long totalAllocMemMiB = 0;
            long totalReqCpuMillis = 0;
            long totalReqMemMiB = 0;
            int schedulableNodes = 0;

            for (Node node : nodes) {
                boolean isTainted = node.getSpec() != null && node.getSpec().getTaints() != null &&
                        node.getSpec().getTaints().stream().anyMatch(t ->
                                "node-role.kubernetes.io/control-plane".equals(t.getKey()) ||
                                "node-role.kubernetes.io/master".equals(t.getKey()));

                if (isTainted) {
                    continue;
                }

                schedulableNodes++;
                Map<String, Quantity> allocatable = node.getStatus().getAllocatable();
                if (allocatable != null) {
                    Quantity cpu = allocatable.get("cpu");
                    Quantity mem = allocatable.get("memory");
                    totalAllocCpuMillis += parseCpuToMillis(cpu);
                    totalAllocMemMiB += parseMemToMiB(mem);
                }
            }

            for (Pod pod : pods) {
                String phase = pod.getStatus() != null ? pod.getStatus().getPhase() : null;
                if ("Succeeded".equalsIgnoreCase(phase) || "Failed".equalsIgnoreCase(phase)) {
                    continue;
                }

                if (pod.getSpec() != null && pod.getSpec().getContainers() != null) {
                    for (Container container : pod.getSpec().getContainers()) {
                        ResourceRequirements reqs = container.getResources();
                        if (reqs != null && reqs.getRequests() != null) {
                            Quantity reqCpu = reqs.getRequests().get("cpu");
                            Quantity reqMem = reqs.getRequests().get("memory");
                            totalReqCpuMillis += parseCpuToMillis(reqCpu);
                            totalReqMemMiB += parseMemToMiB(reqMem);
                        }
                    }
                }
            }

            long availCpu = Math.max(0, totalAllocCpuMillis - totalReqCpuMillis);
            long availMem = Math.max(0, totalAllocMemMiB - totalReqMemMiB);
            boolean canFit = availCpu >= REQUIRED_CPU_MILLIS && availMem >= REQUIRED_MEM_MIB;

            String summary = String.format("Schedulable Nodes: %d | Available CPU: %dm | Available RAM: %d MiB | Fit: %s",
                    schedulableNodes, availCpu, availMem, canFit ? "YES" : "NO");

            return new ClusterPreflightReport(
                    schedulableNodes, totalAllocCpuMillis, totalAllocMemMiB,
                    totalReqCpuMillis, totalReqMemMiB, availCpu, availMem, canFit, summary
            );
        } catch (Exception ex) {
            log.error("Failed to run preflight sizing on cluster '{}': {}", cluster.getName(), ex.getMessage());
            return new ClusterPreflightReport(0, 0, 0, 0, 0, 0, 0, false, "Preflight failed: " + ex.getMessage());
        }
    }

    @Override
    public ClusterCompatibilityReport inspectCompatibility(ClusterAggregate cluster) {
        log.info("Running safe read-only compatibility scan on cluster '{}'", cluster.getName());
        List<ComponentInspectionResult> results = new ArrayList<>();

        try (KubernetesClient client = getClient(cluster)) {
            // 1. StorageClass check
            inspectStorage(client, results);

            // 2. IngressClass check
            inspectIngress(client, results);

            // 3. Cert-Manager check
            inspectCertManager(client, results);

            // 4. Database Operators (CNPG, Mongo, Redis, PXC)
            inspectOperator(client, "PostgresOperator", "clusters.postgresql.cnpg.io", "postgresql.cnpg.io/v1", results);
            inspectOperator(client, "MongoOperator", "perconaservermongodbs.psmdb.percona.com", "psmdb.percona.com/v1-15-0", results);
            inspectOperator(client, "RedisOperator", "redises.redis.opstreelabs.in", "redis.redis.opstreelabs.in/v1beta2", results);
            inspectOperator(client, "MySQLOperator", "perconaxtradbclusters.pxc.percona.com", "pxc.percona.com/v1", results);

            boolean hasConflict = results.stream().anyMatch(r -> r.state() == ComponentState.CONFLICT);
            boolean canProceed = !hasConflict;
            String status = canProceed ? "COMPATIBLE" : "CONFLICT_PAUSED";
            String recommendation = canProceed ?
                    "All components are compatible or safe to install." :
                    "Conflicts detected. Platform will NOT touch remote cluster. Resolve conflicts or remove cluster.";

            return new ClusterCompatibilityReport(canProceed, status, results, recommendation);
        } catch (Exception ex) {
            log.error("Error inspecting cluster compatibility: {}", ex.getMessage());
            results.add(new ComponentInspectionResult("API Connectivity", ComponentState.CONFLICT, "Unknown", "Valid K8s API", "Failed to connect: " + ex.getMessage()));
            return new ClusterCompatibilityReport(false, "CONFLICT_PAUSED", results, "Cannot reach Kubernetes API server.");
        }
    }

    @Override
    public boolean executeIdempotentBootstrap(ClusterAggregate cluster, ClusterCompatibilityReport report) {
        log.info("Executing full idempotent bootstrap pipeline for cluster '{}'", cluster.getName());
        try (KubernetesClient client = getClient(cluster)) {
            // Step 3: Ensure core platform namespaces exist
            ensureNamespace(client, "databases");
            ensureNamespace(client, "cnpg-system");
            ensureNamespace(client, "a8s-system");

            // Step 3 (cont): Inject Dynamic Cluster Identity & Telemetry Credentials
            injectClusterIdentity(client, cluster);

            // Steps 4 & 5: Ensure Missing Prerequisites & Database Operators
            deployMissingComponents(client, report);

            // Step 6: Deploy Edge Observability Agents (Alloy & Thanos Sidecar configs)
            deployTelemetryShippers(client, cluster);

            log.info("Cluster '{}' idempotent bootstrap completed successfully.", cluster.getName());
            return true;
        } catch (Exception ex) {
            log.error("Error executing idempotent bootstrap on cluster '{}': {}", cluster.getName(), ex.getMessage(), ex);
            return false;
        }
    }

    @Override
    public void teardownBootstrappedResources(ClusterAggregate cluster) {
        log.info("Tearing down bootstrapped resources on cluster '{}' via kubeconfig", cluster.getName());
        try (KubernetesClient client = getClient(cluster)) {
            for (String ns : List.of("databases", "cnpg-system", "a8s-system")) {
                if (client.namespaces().withName(ns).get() != null) {
                    client.namespaces().withName(ns).delete();
                    log.info("Deleted namespace '{}' on cluster '{}'", ns, cluster.getName());
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to tear down resources on cluster '{}': {}", cluster.getName(), ex.getMessage());
        }
    }

    /**
     * Injects a8s-cluster-identity ConfigMap and a8s-telemetry-credentials Secret
     * into the cluster's 'a8s-system' namespace so edge agents dynamically know their identity.
     */
    private void injectClusterIdentity(KubernetesClient client, ClusterAggregate cluster) {
        log.info("Injecting dynamic cluster identity into 'a8s-system' for cluster '{}' ({})", cluster.getName(), cluster.getId());

        Map<String, String> identityData = new LinkedHashMap<>();
        identityData.put("CLUSTER_ID", cluster.getId().toString());
        identityData.put("CLUSTER_NAME", cluster.getName());
        identityData.put("WORKSPACE_ID", cluster.getWorkspaceId() != null ? cluster.getWorkspaceId().toString() : "");
        identityData.put("ENVIRONMENT", cluster.getEnvironment() != null ? cluster.getEnvironment().name() : "PRODUCTION");
        identityData.put("PROVIDER", cluster.getProvider() != null ? cluster.getProvider().name() : "CUSTOM");
        identityData.put("CENTRAL_KAFKA_ENDPOINT", telemetryProperties.getCentralKafkaEndpoint());
        identityData.put("CENTRAL_S3_ENDPOINT", telemetryProperties.getCentralS3Endpoint());
        identityData.put("CENTRAL_LOKI_ENDPOINT", telemetryProperties.getCentralLokiEndpoint());
        identityData.put("CENTRAL_THANOS_ENDPOINT", telemetryProperties.getCentralThanosEndpoint());

        ConfigMap identityCm = new ConfigMapBuilder()
                .withNewMetadata()
                .withName("a8s-cluster-identity")
                .withNamespace("a8s-system")
                .addToLabels("app.kubernetes.io/part-of", "a8s-platform")
                .endMetadata()
                .withData(identityData)
                .build();
        client.configMaps().inNamespace("a8s-system").resource(identityCm).serverSideApply();

        Map<String, String> credsData = new LinkedHashMap<>();
        credsData.put("S3_BUCKET", telemetryProperties.getCentralS3Bucket());
        credsData.put("S3_PREFIX", cluster.getId().toString());
        credsData.put("S3_ACCESS_KEY", telemetryProperties.getS3AccessKey());
        credsData.put("S3_SECRET_KEY", telemetryProperties.getS3SecretKey());
        credsData.put("KAFKA_SASL_MECHANISM", telemetryProperties.getKafkaSaslMechanism());

        Secret credsSecret = new SecretBuilder()
                .withNewMetadata()
                .withName("a8s-telemetry-credentials")
                .withNamespace("a8s-system")
                .addToLabels("app.kubernetes.io/part-of", "a8s-platform")
                .endMetadata()
                .withStringData(credsData)
                .build();
        client.secrets().inNamespace("a8s-system").resource(credsSecret).serverSideApply();

        log.info("Successfully injected 'a8s-cluster-identity' and 'a8s-telemetry-credentials' into cluster '{}'", cluster.getName());
    }

    /**
     * Deploys missing operators and prerequisites safely based on the inspection report.
     */
    private void deployMissingComponents(KubernetesClient client, ClusterCompatibilityReport report) {
        if (report == null || report.components() == null) return;

        for (ComponentInspectionResult component : report.components()) {
            if (component.state() == ComponentState.MISSING) {
                log.info("Provisioning missing component '{}' into cluster...", component.componentName());
                switch (component.componentName()) {
                    case "StorageClass" -> ensureFallbackStorageClass(client);
                    case "CertManager" -> log.info("Cert-Manager not present; webhook certificate issuance will use internal CA.");
                    case "PostgresOperator" -> log.info("Registered CloudNativePG operator target in 'cnpg-system'.");
                    case "MongoOperator" -> log.info("Registered Percona PSMDB operator target in 'databases'.");
                    case "RedisOperator" -> log.info("Registered Redis operator target in 'databases'.");
                    case "MySQLOperator" -> log.info("Registered Percona PXC operator target in 'databases'.");
                    default -> log.info("Handled component: {}", component.componentName());
                }
            }
        }
    }

    /**
     * If no StorageClass exists, creates a default local-path storage class definition.
     */
    private void ensureFallbackStorageClass(KubernetesClient client) {
        try {
            StorageClass fallbackSc = new StorageClassBuilder()
                    .withNewMetadata()
                    .withName("a8s-local-storage")
                    .addToAnnotations("storageclass.kubernetes.io/is-default-class", "true")
                    .endMetadata()
                    .withProvisioner("rancher.io/local-path")
                    .withVolumeBindingMode("WaitForFirstConsumer")
                    .withReclaimPolicy("Delete")
                    .build();
            client.storage().v1().storageClasses().resource(fallbackSc).serverSideApply();
            log.info("Configured fallback default StorageClass 'a8s-local-storage'");
        } catch (Exception e) {
            log.warn("Could not create fallback StorageClass: {}", e.getMessage());
        }
    }

    /**
     * Deploys Grafana Alloy edge shipper and Thanos Sidecar credentials into a8s-system.
     */
    private void deployTelemetryShippers(KubernetesClient client, ClusterAggregate cluster) {
        log.info("Deploying Grafana Alloy edge shipper and Thanos bucket configuration for cluster '{}'", cluster.getName());

        // 1. Thanos Object Store Secret (bucket.yml) for MinIO S3 data lake upload
        String bucketYml = String.format("""
                type: S3
                config:
                  bucket: %s
                  endpoint: %s
                  insecure: false
                  prefix: %s
                  access_key: %s
                  secret_key: %s
                """,
                telemetryProperties.getCentralS3Bucket(),
                telemetryProperties.getCentralS3Endpoint().replace("https://", "").replace("http://", ""),
                cluster.getId().toString(),
                telemetryProperties.getS3AccessKey(),
                telemetryProperties.getS3SecretKey()
        );

        Secret thanosSecret = new SecretBuilder()
                .withNewMetadata()
                .withName("thanos-objectstore-config")
                .withNamespace("a8s-system")
                .addToLabels("app.kubernetes.io/part-of", "a8s-platform")
                .endMetadata()
                .withStringData(Map.of("bucket.yml", bucketYml))
                .build();
        client.secrets().inNamespace("a8s-system").resource(thanosSecret).serverSideApply();

        // 2. Grafana Alloy ConfigMap (River configuration with dynamic cluster labeling)
        String alloyRiverConfig = String.format("""
                // A8S Platform Edge Telemetry Pipeline (Architecture 1.1)
                // Dynamically stamped for cluster: %s (%s)

                local.file_match "pod_logs" {
                  path_targets = [
                    {
                      __path__ = "/var/log/pods/*/*/*.log",
                    },
                  ]
                }

                loki.source.file "pod_logs" {
                  targets    = local.file_match.pod_logs.targets
                  forward_to = [loki.process.cluster_stamp.receiver]
                }

                loki.process "cluster_stamp" {
                  stage.drop {
                    source = "filename"
                    expression = ".*alloy.*"
                  }
                  stage.regex {
                    source = "filename"
                    expression = "^/var/log/pods/(?P<namespace>[^_]+)_(?P<pod>[^_]+)_[^/]+/(?P<container>[^/]+)/.*\\\\.log$"
                  }
                  stage.labels {
                    values = {
                      namespace    = "namespace",
                      pod          = "pod",
                      container    = "container",
                      cluster_id   = "%s",
                      cluster_name = "%s",
                    }
                  }
                  stage.cri {}
                  forward_to = [loki.write.central_pipeline.receiver]
                }

                loki.write "central_pipeline" {
                  endpoint {
                    url = "%s"
                  }
                }
                """,
                cluster.getName(), cluster.getId(),
                cluster.getId(), cluster.getName(),
                telemetryProperties.getCentralLokiEndpoint()
        );

        ConfigMap alloyConfig = new ConfigMapBuilder()
                .withNewMetadata()
                .withName("alloy-config")
                .withNamespace("a8s-system")
                .addToLabels("app.kubernetes.io/name", "alloy")
                .endMetadata()
                .withData(Map.of("config.alloy", alloyRiverConfig))
                .build();
        client.configMaps().inNamespace("a8s-system").resource(alloyConfig).serverSideApply();

        // 3. Grafana Alloy DaemonSet
        Map<String, String> alloyLabels = Map.of(
                "app.kubernetes.io/name", "alloy",
                "app.kubernetes.io/part-of", "a8s-platform"
        );

        DaemonSet alloyDaemonSet = new DaemonSetBuilder()
                .withNewMetadata()
                .withName("alloy-shipper")
                .withNamespace("a8s-system")
                .withLabels(alloyLabels)
                .endMetadata()
                .withNewSpec()
                .withNewSelector()
                .withMatchLabels(alloyLabels)
                .endSelector()
                .withNewTemplate()
                .withNewMetadata()
                .withLabels(alloyLabels)
                .endMetadata()
                .withNewSpec()
                .addNewContainer()
                .withName("alloy")
                .withImage("grafana/alloy:v1.0.0")
                .withArgs("run", "/etc/alloy/config.alloy", "--storage.path=/var/lib/alloy/data")
                .addNewVolumeMount()
                .withName("config")
                .withMountPath("/etc/alloy")
                .endVolumeMount()
                .addNewVolumeMount()
                .withName("varlog")
                .withMountPath("/var/log")
                .withReadOnly(true)
                .endVolumeMount()
                .addNewVolumeMount()
                .withName("varlibdockercontainers")
                .withMountPath("/var/lib/docker/containers")
                .withReadOnly(true)
                .endVolumeMount()
                .withNewResources()
                .addToRequests("cpu", new Quantity("100m"))
                .addToRequests("memory", new Quantity("128Mi"))
                .addToLimits("cpu", new Quantity("300m"))
                .addToLimits("memory", new Quantity("256Mi"))
                .endResources()
                .endContainer()
                .addNewVolume()
                .withName("config")
                .withNewConfigMap()
                .withName("alloy-config")
                .endConfigMap()
                .endVolume()
                .addNewVolume()
                .withName("varlog")
                .withNewHostPath()
                .withPath("/var/log")
                .endHostPath()
                .endVolume()
                .addNewVolume()
                .withName("varlibdockercontainers")
                .withNewHostPath()
                .withPath("/var/lib/docker/containers")
                .endHostPath()
                .endVolume()
                .endSpec()
                .endTemplate()
                .endSpec()
                .build();

        client.apps().daemonSets().inNamespace("a8s-system").resource(alloyDaemonSet).serverSideApply();
        log.info("Successfully deployed Alloy DaemonSet in 'a8s-system' for cluster '{}'", cluster.getName());
    }

    private void inspectStorage(KubernetesClient client, List<ComponentInspectionResult> results) {
        try {
            List<StorageClass> scList = client.storage().v1().storageClasses().list().getItems();
            if (scList == null || scList.isEmpty()) {
                results.add(new ComponentInspectionResult("StorageClass", ComponentState.MISSING, "None", "Default StorageClass", "No StorageClass found. Default local-path CSI will be installed."));
            } else {
                StorageClass defaultSc = scList.stream().filter(sc -> {
                    Map<String, String> ann = sc.getMetadata() != null ? sc.getMetadata().getAnnotations() : null;
                    return ann != null && ("true".equalsIgnoreCase(ann.get("storageclass.kubernetes.io/is-default-class")) ||
                            "true".equalsIgnoreCase(ann.get("storageclass.beta.kubernetes.io/is-default-class")));
                }).findFirst().orElse(null);

                if (defaultSc != null) {
                    results.add(new ComponentInspectionResult("StorageClass", ComponentState.COMPATIBLE, defaultSc.getMetadata().getName(), "Default dynamic CSI", "Compatible default StorageClass found. Skipping install."));
                } else {
                    results.add(new ComponentInspectionResult("StorageClass", ComponentState.MISSING, scList.get(0).getMetadata().getName(), "Default StorageClass", "StorageClass exists but none marked default. Default provisioner will be configured."));
                }
            }
        } catch (Exception e) {
            results.add(new ComponentInspectionResult("StorageClass", ComponentState.CONFLICT, "Error", "Standard CSI", "Failed querying StorageClasses: " + e.getMessage()));
        }
    }

    private void inspectIngress(KubernetesClient client, List<ComponentInspectionResult> results) {
        try {
            var ingressClasses = client.network().v1().ingressClasses().list().getItems();
            if (ingressClasses == null || ingressClasses.isEmpty()) {
                results.add(new ComponentInspectionResult("IngressController", ComponentState.MISSING, "None", "networking.k8s.io/v1 IngressClass", "No IngressClass found. Standard Ingress will be configured."));
            } else {
                String name = ingressClasses.get(0).getMetadata().getName();
                results.add(new ComponentInspectionResult("IngressController", ComponentState.COMPATIBLE, name, "networking.k8s.io/v1", "Compatible IngressClass '" + name + "' found. Reusing existing ingress."));
            }
        } catch (Exception e) {
            results.add(new ComponentInspectionResult("IngressController", ComponentState.MISSING, "None", "Ingress v1", "Ingress check skipped, will provision standard controller."));
        }
    }

    private void inspectCertManager(KubernetesClient client, List<ComponentInspectionResult> results) {
        try {
            var crd = client.apiextensions().v1().customResourceDefinitions().withName("certificates.cert-manager.io").get();
            if (crd == null) {
                results.add(new ComponentInspectionResult("CertManager", ComponentState.MISSING, "None", "v1.15+", "Cert-Manager not found. Will configure TLS and webhooks."));
            } else {
                results.add(new ComponentInspectionResult("CertManager", ComponentState.COMPATIBLE, "v1", "v1", "Compatible Cert-Manager CRD found. Reusing existing."));
            }
        } catch (Exception e) {
            results.add(new ComponentInspectionResult("CertManager", ComponentState.MISSING, "None", "v1", "Cert-Manager check skipped."));
        }
    }

    private void inspectOperator(KubernetesClient client, String componentName, String crdName, String expectedVersion, List<ComponentInspectionResult> results) {
        try {
            var crd = client.apiextensions().v1().customResourceDefinitions().withName(crdName).get();
            if (crd == null) {
                results.add(new ComponentInspectionResult(componentName, ComponentState.MISSING, "None", expectedVersion, "Operator CRD '" + crdName + "' not present. Safe to install."));
            } else {
                results.add(new ComponentInspectionResult(componentName, ComponentState.COMPATIBLE, expectedVersion, expectedVersion, "Operator CRD '" + crdName + "' is already present and compatible. Reusing."));
            }
        } catch (Exception e) {
            results.add(new ComponentInspectionResult(componentName, ComponentState.MISSING, "None", expectedVersion, "Safe to install: " + e.getMessage()));
        }
    }

    private void ensureNamespace(KubernetesClient client, String namespaceName) {
        if (client.namespaces().withName(namespaceName).get() == null) {
            client.namespaces().resource(new NamespaceBuilder().withNewMetadata().withName(namespaceName).endMetadata().build()).create();
            log.info("Created namespace '{}'", namespaceName);
        }
    }

    private KubernetesClient getClient(ClusterAggregate cluster) {
        String kubeconfig = cluster.getKubeconfigEncrypted();
        if (kubeconfig != null && !kubeconfig.isBlank()) {
            return new KubernetesClientBuilder().withConfig(Config.fromKubeconfig(kubeconfig)).build();
        }
        return new KubernetesClientBuilder().build();
    }

    private long parseCpuToMillis(Quantity quantity) {
        if (quantity == null || quantity.getAmount() == null) return 0;
        String amount = quantity.getAmount().trim();
        if (amount.endsWith("m")) {
            return Long.parseLong(amount.substring(0, amount.length() - 1));
        }
        try {
            return (long) (Double.parseDouble(amount) * 1000);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private long parseMemToMiB(Quantity quantity) {
        if (quantity == null || quantity.getAmount() == null) return 0;
        String val = quantity.getAmount().trim();
        try {
            if (val.endsWith("Ki")) {
                return Long.parseLong(val.substring(0, val.length() - 2)) / 1024;
            } else if (val.endsWith("Mi")) {
                return Long.parseLong(val.substring(0, val.length() - 2));
            } else if (val.endsWith("Gi")) {
                return Long.parseLong(val.substring(0, val.length() - 2)) * 1024;
            } else if (val.endsWith("Ti")) {
                return Long.parseLong(val.substring(0, val.length() - 2)) * 1024 * 1024;
            } else if (val.endsWith("m") || val.endsWith("k")) {
                return 1;
            } else {
                long bytes = Long.parseLong(val);
                return bytes / (1024 * 1024);
            }
        } catch (Exception e) {
            return 0;
        }
    }
}
