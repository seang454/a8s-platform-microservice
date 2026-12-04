package co.istad.cluster.application.agent;

import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.GrpcSslContexts;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.netty.shaded.io.netty.handler.ssl.SslContext;
import io.grpc.netty.shaded.io.netty.handler.ssl.SslContextBuilder;
import io.grpc.netty.shaded.io.netty.handler.ssl.SslProvider;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import javax.net.ssl.KeyManagerFactory;
import java.io.IOException;
import java.io.InputStream;
import java.security.KeyStore;
import java.util.concurrent.TimeUnit;

/**
 * Embedded gRPC Netty server lifecycle for in-cluster a8s-agent bidirectional streaming.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AgentGrpcServerLifecycle {

    private static final int MAX_MESSAGE_SIZE_BYTES = 16 * 1024 * 1024; // 16 MB

    private final AgentGrpcTunnelService agentGrpcTunnelService;

    @Value("${a8s.agent.grpc-port:9091}")
    private int grpcPort;

    @Value("${a8s.agent.grpc-server-tls:true}")
    private boolean grpcServerTls;

    private Server server;

    @PostConstruct
    public void start() throws Exception {
        NettyServerBuilder builder = NettyServerBuilder.forPort(grpcPort)
                .addService(agentGrpcTunnelService)
                .maxInboundMessageSize(MAX_MESSAGE_SIZE_BYTES)
                .permitKeepAliveWithoutCalls(true)
                .permitKeepAliveTime(15, TimeUnit.SECONDS);

        if (grpcServerTls) {
            ClassPathResource keystoreResource = new ClassPathResource("grpc-tls.p12");
            if (keystoreResource.exists()) {
                char[] password = "changeit".toCharArray();
                KeyStore keyStore = KeyStore.getInstance("PKCS12");
                try (InputStream is = keystoreResource.getInputStream()) {
                    keyStore.load(is, password);
                }
                KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
                kmf.init(keyStore, password);
                SslContext sslContext = GrpcSslContexts.configure(
                        SslContextBuilder.forServer(kmf), SslProvider.JDK
                ).build();
                builder.sslContext(sslContext);
                log.info("Enabled TLS (ALPN h2) on a8s-cluster gRPC server");
            }
        }

        server = builder.build().start();
        log.info("a8s-cluster gRPC Agent Tunnel server started on port {} (tls={})", grpcPort, grpcServerTls);
    }

    @PreDestroy
    public void stop() {
        if (server != null) {
            log.info("Shutting down a8s-cluster gRPC Agent Tunnel server...");
            server.shutdown();
            try {
                if (!server.awaitTermination(5, TimeUnit.SECONDS)) {
                    server.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                server.shutdownNow();
            }
        }
    }
}
