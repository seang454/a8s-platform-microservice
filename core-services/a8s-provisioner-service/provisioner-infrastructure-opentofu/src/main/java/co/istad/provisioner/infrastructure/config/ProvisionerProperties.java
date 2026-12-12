package co.istad.provisioner.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "a8s.provisioner")
public class ProvisionerProperties {
    private String workDir = System.getProperty("java.io.tmpdir") + "/a8s-provisioner";
    private String kubesprayRepoDir = "";
    private String ansibleRunnerMode = "DOCKER"; // DOCKER | WSL | NATIVE | KUBERNETES_JOB
    private String kubesprayDockerImage = "a8s-kubespray-runner:latest";
    private String kubernetesJobNamespace = "a8s-provisioner";
    private int kubernetesJobTimeoutMinutes = 45;
    private int kubernetesJobTtlSeconds = 3600;
    private String kubernetesJobServiceAccount = "";
    private String kubernetesJobImagePullPolicy = "IfNotPresent";
    private String secretEncryptionKey = "a8s-dev-default-32byte-masterkey";
    // Phase 2 Remote Locked Terraform State (local | gcs | pg)
    private String tfBackendType = "local";
    private String tfBackendGcsBucket = "";
    private String tfBackendPgConnStr = "";
    // Phase 2 Automated etcd S3 / GCS Snapshots
    private String etcdS3Bucket = "";
    private String etcdS3Endpoint = "";
    private String etcdS3AccessKey = "";
    private String etcdS3SecretKey = "";
}
