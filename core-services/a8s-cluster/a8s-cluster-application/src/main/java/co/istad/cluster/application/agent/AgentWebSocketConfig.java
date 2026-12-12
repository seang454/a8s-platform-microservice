package co.istad.cluster.application.agent;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class AgentWebSocketConfig implements WebSocketConfigurer {

    private static final int MAX_WS_MESSAGE_SIZE_BYTES = 16 * 1024 * 1024; // 16 MB

    private final AgentWebSocketHandler agentWebSocketHandler;
    private final K8sExecWebSocketHandler k8sExecWebSocketHandler;

    @Bean
    public ServletServerContainerFactoryBean createWebSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(MAX_WS_MESSAGE_SIZE_BYTES);
        container.setMaxBinaryMessageBufferSize(MAX_WS_MESSAGE_SIZE_BYTES);
        return container;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(agentWebSocketHandler,
                        "/api/v1/clusters/agent/ws",
                        "/api/v1/agent/connect")
                .setAllowedOriginPatterns("*");

        // Browser-facing interactive pod exec (authenticated by a short-lived single-use ticket)
        registry.addHandler(k8sExecWebSocketHandler, "/api/v1/clusters/exec/ws")
                .setAllowedOriginPatterns("*");
    }
}
