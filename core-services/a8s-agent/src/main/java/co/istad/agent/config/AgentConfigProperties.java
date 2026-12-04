package co.istad.agent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "a8s.agent")
public class AgentConfigProperties {
    private String wsUrl = "ws://localhost:9999/api/v1/agent/connect";
    private String grpcTarget = "";
    private boolean grpcTls = false;
    private String token = "";
    private String clusterId = "";
    private String clusterName = "local-cluster";
    private String ingressDomain = "seang.shop";
}
