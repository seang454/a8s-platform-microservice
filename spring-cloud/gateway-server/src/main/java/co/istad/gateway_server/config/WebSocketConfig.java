package co.istad.gateway_server.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.reactive.socket.server.WebSocketService;
import org.springframework.web.reactive.socket.server.support.HandshakeWebSocketService;
import org.springframework.web.reactive.socket.server.upgrade.ReactorNettyRequestUpgradeStrategy;
import reactor.netty.http.server.WebsocketServerSpec;

/**
 * Raises the inbound Netty WebSocket frame payload limit from 64 KB to 10 MB
 * so large Kubernetes API responses proxied by a8s-agent do not trigger close code 1002.
 */
@Configuration
public class WebSocketConfig {

    private static final int MAX_FRAME_PAYLOAD_BYTES = 10 * 1024 * 1024;

    @Bean
    @Primary
    public WebSocketService webSocketService() {
        ReactorNettyRequestUpgradeStrategy strategy = new ReactorNettyRequestUpgradeStrategy(
                () -> WebsocketServerSpec.builder().maxFramePayloadLength(MAX_FRAME_PAYLOAD_BYTES)
        );
        return new HandshakeWebSocketService(strategy);
    }
}
