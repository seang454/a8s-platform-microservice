package co.istad.agent.grpc;

import co.istad.agent.config.AgentConfigProperties;
import co.istad.agent.service.AgentCommandExecutor;
import co.istad.agent.service.InClusterBootstrapExecutor;
import co.istad.cluster.grpc.AgentHello;
import co.istad.cluster.grpc.AgentMessage;
import co.istad.cluster.grpc.AgentTunnelServiceGrpc;
import co.istad.cluster.grpc.BootstrapCommand;
import co.istad.cluster.grpc.BootstrapLog;
import co.istad.cluster.grpc.BootstrapResult;
import co.istad.cluster.grpc.HelmCommand;
import co.istad.cluster.grpc.HelmCommandResult;
import co.istad.cluster.grpc.K8sApiRequest;
import co.istad.cluster.grpc.K8sApiResponse;
import co.istad.cluster.grpc.Ping;
import co.istad.cluster.grpc.ServerMessage;
import co.istad.cluster.grpc.TeardownResult;
import io.grpc.ManagedChannel;
import io.grpc.netty.shaded.io.grpc.netty.GrpcSslContexts;
import io.grpc.netty.shaded.io.grpc.netty.NettyChannelBuilder;
import io.grpc.netty.shaded.io.netty.handler.ssl.SslProvider;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * gRPC Bidirectional Streaming client connecting outbound from a8s-agent to a8s-cluster.
 * Active whenever a8s.agent.grpc-target (A8S_GRPC_TARGET) is configured.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AgentGrpcClientRunner {

    private static final int MAX_MESSAGE_SIZE_BYTES = 16 * 1024 * 1024; // 16 MB

    private final AgentConfigProperties properties;
    private final InClusterBootstrapExecutor bootstrapExecutor;
    private final AgentCommandExecutor commandExecutor;

    private final AtomicReference<ManagedChannel> activeChannel = new AtomicReference<>();
    private final AtomicReference<StreamObserver<AgentMessage>> activeRequestStream = new AtomicReference<>();

    @PostConstruct
    public void init() {
        connectIfDisconnected();
    }

    @Scheduled(fixedDelay = 5000)
    public void reconnectLoop() {
        connectIfDisconnected();
    }

    @Scheduled(fixedDelay = 20000)
    public void heartbeat() {
        StreamObserver<AgentMessage> stream = activeRequestStream.get();
        if (stream != null) {
            send(stream, AgentMessage.newBuilder().setPing(Ping.getDefaultInstance()).build());
        }
    }

    @PreDestroy
    public void shutdown() {
        closeActiveConnection();
    }

    private void connectIfDisconnected() {
        String target = properties.getGrpcTarget();
        if (target == null || target.isBlank()) {
            return;
        }
        if (activeRequestStream.get() != null) {
            return;
        }
        if (properties.getToken() == null || properties.getToken().isBlank()) {
            log.warn("A8S_AGENT_TOKEN is not set. Waiting for configuration...");
            return;
        }

        try {
            log.info("Connecting outbound gRPC stream to a8s-cluster at {} (tls={})...", target, properties.isGrpcTls());
            NettyChannelBuilder channelBuilder = NettyChannelBuilder.forTarget(target)
                    .maxInboundMessageSize(MAX_MESSAGE_SIZE_BYTES)
                    .keepAliveTime(20, TimeUnit.SECONDS)
                    .keepAliveTimeout(10, TimeUnit.SECONDS)
                    .keepAliveWithoutCalls(true);
            if (properties.isGrpcTls()) {
                channelBuilder.useTransportSecurity()
                        .sslContext(GrpcSslContexts.forClient()
                                .sslProvider(SslProvider.JDK)
                                .build());
            } else {
                channelBuilder.usePlaintext();
            }

            ManagedChannel channel = channelBuilder.build();
            AgentTunnelServiceGrpc.AgentTunnelServiceStub stub = AgentTunnelServiceGrpc.newStub(channel);

            StreamObserver<ServerMessage> responseObserver = new StreamObserver<>() {
                @Override
                public void onNext(ServerMessage msg) {
                    handleServerMessage(msg);
                }

                @Override
                public void onError(Throwable t) {
                    log.warn("gRPC stream error: {}. Reconnecting in 5s...", t.getMessage());
                    closeActiveConnection();
                }

                @Override
                public void onCompleted() {
                    log.warn("gRPC stream completed by server. Reconnecting in 5s...");
                    closeActiveConnection();
                }
            };

            StreamObserver<AgentMessage> requestStream = stub.connect(responseObserver);
            activeChannel.set(channel);
            activeRequestStream.set(requestStream);

            String k8sVersion = bootstrapExecutor.detectKubernetesVersion();
            send(requestStream, AgentMessage.newBuilder()
                    .setHello(AgentHello.newBuilder()
                            .setToken(properties.getToken())
                            .setK8SVersion(k8sVersion)
                            .setApiServerEndpoint("https://kubernetes.default.svc")
                            .setProxyEnabled(true)
                            .build())
                    .build());

            log.info("Outbound gRPC tunnel established to {}", target);
        } catch (Exception ex) {
            log.warn("Failed to open gRPC tunnel to {}: {}. Retrying in 5s...", target, ex.getMessage());
            closeActiveConnection();
        }
    }

    private void handleServerMessage(ServerMessage msg) {
        StreamObserver<AgentMessage> stream = activeRequestStream.get();
        if (stream == null) return;

        switch (msg.getPayloadCase()) {
            case K8S_API_REQUEST -> Thread.startVirtualThread(() -> {
                K8sApiRequest req = msg.getK8SApiRequest();
                var res = commandExecutor.executeK8sApiRequest(
                        req.getMethod(), req.getPath(), req.getBody(), req.getContentType(), req.getCookie()
                );
                K8sApiResponse.Builder respBuilder = K8sApiResponse.newBuilder()
                        .setRequestId(req.getRequestId())
                        .setStatusCode(res.statusCode())
                        .setBody(res.body() != null ? res.body() : "");
                if (res.rawBody() != null && res.rawBody().length > 0) {
                    respBuilder.setRawBody(com.google.protobuf.ByteString.copyFrom(res.rawBody()));
                }
                if (res.contentType() != null && !res.contentType().isBlank()) {
                    respBuilder.setContentType(res.contentType());
                }
                send(stream, AgentMessage.newBuilder()
                        .setK8SApiResponse(respBuilder.build())
                        .build());
            });
            case HELM_COMMAND -> Thread.startVirtualThread(() -> {
                HelmCommand cmd = msg.getHelmCommand();
                var res = commandExecutor.executeHelmCommand(
                        cmd.getAction(), cmd.getReleaseName(), cmd.getNamespace(),
                        cmd.getRepoName(), cmd.getRepoUrl(), cmd.getChart(),
                        cmd.getVersion(), cmd.getTimeout()
                );
                send(stream, AgentMessage.newBuilder()
                        .setHelmCommandResult(HelmCommandResult.newBuilder()
                                .setRequestId(cmd.getRequestId())
                                .setSuccess(res.success())
                                .setOutput(res.output())
                                .build())
                        .build());
            });
            case BOOTSTRAP_COMMAND -> Thread.startVirtualThread(() -> {
                BootstrapCommand cmd = msg.getBootstrapCommand();
                Map<String, Object> legacyMap = new LinkedHashMap<>();
                legacyMap.put("clusterId", cmd.getClusterId());
                legacyMap.put("clusterName", cmd.getClusterName());
                legacyMap.put("workspaceId", cmd.getWorkspaceId());
                legacyMap.put("environment", cmd.getEnvironment());
                legacyMap.put("provider", cmd.getProvider());
                legacyMap.put("defaultIngressDomain", cmd.getDefaultIngressDomain());
                legacyMap.put("storageProvider", cmd.getStorageProvider());
                boolean success = bootstrapExecutor.executeBootstrap(legacyMap, line ->
                        send(stream, AgentMessage.newBuilder()
                                .setBootstrapLog(BootstrapLog.newBuilder().setMessage(line).build())
                                .build())
                );
                send(stream, AgentMessage.newBuilder()
                        .setBootstrapResult(BootstrapResult.newBuilder()
                                .setSuccess(success)
                                .setMessage(success ? "Cluster bootstrapped and ready." : "Bootstrap encountered errors.")
                                .build())
                        .build());
            });
            case TEARDOWN_COMMAND -> Thread.startVirtualThread(() -> {
                boolean success = bootstrapExecutor.executeTeardown(line -> log.info("[TEARDOWN] {}", line));
                send(stream, AgentMessage.newBuilder()
                        .setTeardownResult(TeardownResult.newBuilder().setSuccess(success).build())
                        .build());
            });
            case PONG, PAYLOAD_NOT_SET -> {}
        }
    }

    private void send(StreamObserver<AgentMessage> stream, AgentMessage message) {
        try {
            synchronized (stream) {
                stream.onNext(message);
            }
        } catch (Exception ex) {
            log.warn("Failed to send gRPC message: {}", ex.getMessage());
            closeActiveConnection();
        }
    }

    private void closeActiveConnection() {
        StreamObserver<AgentMessage> stream = activeRequestStream.getAndSet(null);
        if (stream != null) {
            try {
                synchronized (stream) {
                    stream.onCompleted();
                }
            } catch (Exception ignored) {}
        }
        ManagedChannel channel = activeChannel.getAndSet(null);
        if (channel != null) {
            channel.shutdownNow();
        }
    }
}
