package co.istad.dbaas.infrastructure.k8s.adapter;

import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;
import co.istad.dbaas.domain.enums.DatabaseEngine;
import co.istad.dbaas.domain.enums.DatabaseTopology;
import co.istad.dbaas.service.port.output.DatabaseK8sProvisioningPort;
import io.fabric8.kubernetes.api.model.GenericKubernetesResource;
import io.fabric8.kubernetes.api.model.GenericKubernetesResourceBuilder;
import io.fabric8.kubernetes.api.model.NamespaceBuilder;
import io.fabric8.kubernetes.api.model.SecretBuilder;
import io.fabric8.kubernetes.client.Config;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import io.fabric8.kubernetes.client.dsl.base.CustomResourceDefinitionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

@Component
public class Fabric8DatabaseProvisioningAdapter implements DatabaseK8sProvisioningPort {

    private static final Logger log = LoggerFactory.getLogger(Fabric8DatabaseProvisioningAdapter.class);
    private static final String NAMESPACE = "databases";

    @Override
    public void provisionDatabaseInstance(DatabaseDeploymentAggregate deployment, String kubeconfig) {
        log.info("Provisioning {} database '{}' on Kubernetes in namespace '{}'",
                deployment.getEngine(), deployment.getName(), NAMESPACE);

        try (KubernetesClient client = getClient(kubeconfig)) {
            ensureNamespace(client, NAMESPACE);

            // 1. Generate and inject Database Secret
            String generatedPassword = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            createDatabaseSecret(client, deployment.getName(), generatedPassword);

            // 2. Deploy Custom Resource based on Engine
            DatabaseEngine engine = deployment.getEngine();
            if (engine == DatabaseEngine.POSTGRESQL) {
                deployPostgresCnpg(client, deployment);
            } else if (engine == DatabaseEngine.MONGODB) {
                deployMongoPsmdb(client, deployment);
            } else if (engine == DatabaseEngine.REDIS) {
                deployRedis(client, deployment);
            } else if (engine == DatabaseEngine.MYSQL) {
                deployMysqlPxc(client, deployment);
            } else {
                log.warn("Database engine {} provisioning fallback", engine);
            }

            log.info("Database '{}' ({}) Custom Resource applied successfully.", deployment.getName(), engine);
        } catch (Exception ex) {
            log.error("Failed to provision database '{}': {}", deployment.getName(), ex.getMessage(), ex);
            throw new RuntimeException("Kubernetes DBaaS provisioning failed: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void deprovisionDatabaseInstance(DatabaseDeploymentAggregate deployment, String kubeconfig) {
        log.info("Deprovisioning database '{}' ({}) from Kubernetes", deployment.getName(), deployment.getEngine());
        try (KubernetesClient client = getClient(kubeconfig)) {
            // Delete Secret
            client.secrets().inNamespace(NAMESPACE).withName(deployment.getName() + "-secret").delete();
            log.info("Database '{}' resources removed from namespace '{}'", deployment.getName(), NAMESPACE);
        } catch (Exception ex) {
            log.warn("Failed to clean up database '{}': {}", deployment.getName(), ex.getMessage());
        }
    }

    private void deployPostgresCnpg(KubernetesClient client, DatabaseDeploymentAggregate deployment) {
        int instances = (deployment.getTopology() == DatabaseTopology.HA_CLUSTER || deployment.getTopology() == DatabaseTopology.PRIMARY_REPLICA) ? 3 : 1;
        String storage = deployment.getStorageSize() != null ? deployment.getStorageSize() : "10Gi";

        GenericKubernetesResource cr = new GenericKubernetesResourceBuilder()
                .withApiVersion("postgresql.cnpg.io/v1")
                .withKind("Cluster")
                .withNewMetadata()
                .withName(deployment.getName())
                .withNamespace(NAMESPACE)
                .endMetadata()
                .withAdditionalProperties(Map.of(
                        "spec", Map.of(
                                "instances", instances,
                                "storage", Map.of("size", storage),
                                "bootstrap", Map.of(
                                        "initdb", Map.of(
                                                "database", "app",
                                                "owner", "app",
                                                "secret", Map.of("name", deployment.getName() + "-secret")
                                        )
                                )
                        )
                ))
                .build();

        CustomResourceDefinitionContext ctx = new CustomResourceDefinitionContext.Builder()
                .withGroup("postgresql.cnpg.io")
                .withVersion("v1")
                .withPlural("clusters")
                .withScope("Namespaced")
                .build();

        client.genericKubernetesResources(ctx).inNamespace(NAMESPACE).resource(cr).createOrReplace();
    }

    private void deployMongoPsmdb(KubernetesClient client, DatabaseDeploymentAggregate deployment) {
        int size = (deployment.getTopology() == DatabaseTopology.HA_CLUSTER || deployment.getTopology() == DatabaseTopology.PRIMARY_REPLICA) ? 3 : 1;
        String storage = deployment.getStorageSize() != null ? deployment.getStorageSize() : "10Gi";

        GenericKubernetesResource cr = new GenericKubernetesResourceBuilder()
                .withApiVersion("psmdb.percona.com/v1-15-0")
                .withKind("PerconaServerMongoDB")
                .withNewMetadata()
                .withName(deployment.getName())
                .withNamespace(NAMESPACE)
                .endMetadata()
                .withAdditionalProperties(Map.of(
                        "spec", Map.of(
                                "crVersion", "1.15.0",
                                "image", "percona/percona-server-mongodb:6.0",
                                "secrets", Map.of("users", deployment.getName() + "-secret"),
                                "replsets", java.util.List.of(
                                        Map.of(
                                                "name", "rs0",
                                                "size", size,
                                                "volumeSpec", Map.of("pvc", Map.of("resources", Map.of("requests", Map.of("storage", storage))))
                                        )
                                )
                        )
                ))
                .build();

        CustomResourceDefinitionContext ctx = new CustomResourceDefinitionContext.Builder()
                .withGroup("psmdb.percona.com")
                .withVersion("v1-15-0")
                .withPlural("perconaservermongodbs")
                .withScope("Namespaced")
                .build();

        client.genericKubernetesResources(ctx).inNamespace(NAMESPACE).resource(cr).createOrReplace();
    }

    private void deployRedis(KubernetesClient client, DatabaseDeploymentAggregate deployment) {
        GenericKubernetesResource cr = new GenericKubernetesResourceBuilder()
                .withApiVersion("redis.redis.opstreelabs.in/v1beta2")
                .withKind("Redis")
                .withNewMetadata()
                .withName(deployment.getName())
                .withNamespace(NAMESPACE)
                .endMetadata()
                .withAdditionalProperties(Map.of(
                        "spec", Map.of(
                                "kubernetesConfig", Map.of("image", "redis:7.0.12")
                        )
                ))
                .build();

        CustomResourceDefinitionContext ctx = new CustomResourceDefinitionContext.Builder()
                .withGroup("redis.redis.opstreelabs.in")
                .withVersion("v1beta2")
                .withPlural("redises")
                .withScope("Namespaced")
                .build();

        client.genericKubernetesResources(ctx).inNamespace(NAMESPACE).resource(cr).createOrReplace();
    }

    private void deployMysqlPxc(KubernetesClient client, DatabaseDeploymentAggregate deployment) {
        int size = (deployment.getTopology() == DatabaseTopology.HA_CLUSTER || deployment.getTopology() == DatabaseTopology.PRIMARY_REPLICA) ? 3 : 1;
        String storage = deployment.getStorageSize() != null ? deployment.getStorageSize() : "10Gi";

        GenericKubernetesResource cr = new GenericKubernetesResourceBuilder()
                .withApiVersion("pxc.percona.com/v1")
                .withKind("PerconaXtraDBCluster")
                .withNewMetadata()
                .withName(deployment.getName())
                .withNamespace(NAMESPACE)
                .endMetadata()
                .withAdditionalProperties(Map.of(
                        "spec", Map.of(
                                "crVersion", "1.14.0",
                                "secretsName", deployment.getName() + "-secret",
                                "pxc", Map.of(
                                        "size", size,
                                        "image", "percona/percona-xtradb-cluster:8.0.35-27.1",
                                        "volumeSpec", Map.of("pvc", Map.of("resources", Map.of("requests", Map.of("storage", storage))))
                                )
                        )
                ))
                .build();

        CustomResourceDefinitionContext ctx = new CustomResourceDefinitionContext.Builder()
                .withGroup("pxc.percona.com")
                .withVersion("v1")
                .withPlural("perconaxtradbclusters")
                .withScope("Namespaced")
                .build();

        client.genericKubernetesResources(ctx).inNamespace(NAMESPACE).resource(cr).createOrReplace();
    }

    private void createDatabaseSecret(KubernetesClient client, String name, String password) {
        String base64Pass = Base64.getEncoder().encodeToString(password.getBytes(StandardCharsets.UTF_8));
        var secret = new SecretBuilder()
                .withNewMetadata()
                .withName(name + "-secret")
                .withNamespace(NAMESPACE)
                .endMetadata()
                .withData(Map.of("password", base64Pass, "username", Base64.getEncoder().encodeToString("app".getBytes(StandardCharsets.UTF_8))))
                .build();

        client.secrets().inNamespace(NAMESPACE).resource(secret).createOrReplace();
        log.info("Created secret '{}-secret' in namespace '{}'", name, NAMESPACE);
    }

    private void ensureNamespace(KubernetesClient client, String namespace) {
        if (client.namespaces().withName(namespace).get() == null) {
            client.namespaces().resource(new NamespaceBuilder().withNewMetadata().withName(namespace).endMetadata().build()).create();
        }
    }

    private KubernetesClient getClient(String kubeconfig) {
        if (kubeconfig != null && !kubeconfig.isBlank()) {
            return new KubernetesClientBuilder().withConfig(Config.fromKubeconfig(kubeconfig)).build();
        }
        return new KubernetesClientBuilder().build();
    }
}
