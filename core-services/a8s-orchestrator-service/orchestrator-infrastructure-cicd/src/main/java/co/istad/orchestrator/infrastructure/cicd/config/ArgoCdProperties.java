package co.istad.orchestrator.infrastructure.cicd.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "argocd")
public class ArgoCdProperties {
    private boolean enabled = true;
    private String serverUrl = "https://argocd-production.seang.shop";
    private String token;
    private String username;
    private String password;
    private boolean bypassSslVerification = true;
    private String defaultRepoUrl = "https://github.com/seang454/db-cluster-gitops.git";
    private String blueprintsRepoUrl = "https://github.com/seang454/a8s-blueprints.git";
    private String defaultRevision = "master";
}
