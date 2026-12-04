package co.istad.cluster.infrastructure.helm.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "argocd")
public class ArgoCdProperties {
    private boolean enabled = true;
    private String serverUrl = "https://argocd-pro.seang.shop";
    private String token;
    private String username;
    private String password;
    private boolean bypassSslVerification = true;
}
