package co.istad.cluster.application.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "a8s.agent")
public class AgentProperties {
    private String publicBaseUrl = "http://localhost:9999";
    private String wsUrl = "ws://localhost:9999/api/v1/agent/connect";
    private String image = "ghcr.io/istad-a8s/a8s-agent:latest";
    private int grpcPort = 9091;
    private String grpcTarget = "";
    private boolean grpcTls = false;
}
