package co.istad.provisioner.infrastructure.adapter;

import co.istad.provisioner.infrastructure.config.ProvisionerProperties;
import co.istad.provisioner.infrastructure.security.ClusterSecretEncryptor;
import io.fabric8.kubernetes.api.model.Secret;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class KubernetesJobPipelineRunnerTest {

    @Test
    void buildsJobAndInputSecretWithFileCredentialsAndServiceAccount(@TempDir Path tempDir) throws Exception {
        ProvisionerProperties props = new ProvisionerProperties();
        props.setKubesprayDockerImage("registry.example.com/a8s-kubespray-runner:v1");
        props.setKubernetesJobNamespace("a8s-provisioner");
        props.setKubernetesJobServiceAccount("a8s-provisioner-sa");
        props.setKubernetesJobTtlSeconds(1800);

        KubernetesJobPipelineRunner runner = new KubernetesJobPipelineRunner(props, new ClusterSecretEncryptor(props));

        Path gcpKey = tempDir.resolve("gcp-sa.json");
        Files.writeString(gcpKey, "{\"type\":\"service_account\"}", StandardCharsets.UTF_8);

        Map<String, String> env = new LinkedHashMap<>();
        env.put("GOOGLE_APPLICATION_CREDENTIALS", gcpKey.toString());
        env.put("GOOGLE_PROJECT", "my-gcp-project");

        Secret secret = runner.buildInputSecret("a8s-provisioner", "prov-sec-123", "{\"cluster_engine\":\"K3S\"}", "SSH_KEY_DATA", env);
        assertTrue(secret.getData().containsKey("cluster-spec.json"));
        assertTrue(secret.getData().containsKey("id_ed25519"));
        assertTrue(secret.getData().containsKey("cred-google_application_credentials"));
        assertEquals("/secrets/cred-google_application_credentials", env.get("GOOGLE_APPLICATION_CREDENTIALS"));

        Job job = runner.buildJob("a8s-provisioner", "prov-job-123", "prov-sec-123", "apply", env);
        assertEquals(0, job.getSpec().getBackoffLimit());
        assertEquals(1800, job.getSpec().getTtlSecondsAfterFinished());
        assertEquals("a8s-provisioner-sa", job.getSpec().getTemplate().getSpec().getServiceAccountName());
        var container = job.getSpec().getTemplate().getSpec().getContainers().get(0);
        assertEquals("registry.example.com/a8s-kubespray-runner:v1", container.getImage());
        assertTrue(container.getEnv().stream().anyMatch(e -> "A8S_EMIT_JOB_OUTPUT".equals(e.getName()) && "true".equals(e.getValue())));
        assertTrue(container.getEnv().stream().anyMatch(e -> "GOOGLE_PROJECT".equals(e.getName()) && "my-gcp-project".equals(e.getValue())));
    }

    @Test
    void parsesNodesAndSshKeyFromJobOutputMarker() {
        ProvisionerProperties props = new ProvisionerProperties();
        KubernetesJobPipelineRunner runner = new KubernetesJobPipelineRunner(props, new ClusterSecretEncryptor(props));

        String rawLogs = """
                --- Running OpenTofu ---
                Apply complete!
                ===A8S_JOB_OUTPUT_BEGIN===
                {"nodes":[{"name":"master01","role":"control_plane","public_ip":"34.1.2.3"}],"sshPrivateKey":"PRIVATE_KEY_BODY"}
                ===A8S_JOB_OUTPUT_END===
                """;

        KubernetesJobPipelineRunner.ParsedJobOutput parsed = runner.parseJobOutput(rawLogs);
        assertFalse(parsed.cleanLogs().contains("A8S_JOB_OUTPUT_BEGIN"));
        assertTrue(parsed.cleanLogs().contains("Apply complete!"));
        assertEquals(1, parsed.nodes().size());
        assertEquals("master01", parsed.nodes().get(0).get("name"));
        assertEquals("PRIVATE_KEY_BODY", parsed.sshPrivateKey());
    }
}
