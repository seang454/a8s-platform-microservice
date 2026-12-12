package co.istad.orchestrator.infrastructure.cicd.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "jenkins")
public class JenkinsProperties {
    private boolean enabled = true;
    private String baseUrl = "https://jenkins-production.seang.shop";
    private String username = "admin";
    private String apiToken = "";
    private String microserviceJobName = "deploy-microservices";
    private String defaultPlatformDomain = "seang.shop";
    private String gitopsBranch = "main";
    private boolean bypassSslVerification = true;
}
