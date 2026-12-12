package co.istad.agent.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared in-cluster executor for Kubernetes API requests and Helm commands,
 * used by both the gRPC tunnel client and WebSocket fallback runner.
 */
@Component
@Slf4j
public class AgentCommandExecutor {

    private static final Path SA_TOKEN_PATH = Path.of("/var/run/secrets/kubernetes.io/serviceaccount/token");

    public record ApiExecutionResult(int statusCode, String body, byte[] rawBody, String contentType) {
        public ApiExecutionResult(int statusCode, String body) {
            this(statusCode, body, body != null ? body.getBytes(StandardCharsets.UTF_8) : new byte[0], "application/json");
        }
    }
    public record HelmExecutionResult(boolean success, String output) {}

    private final HttpClient k8sHttpClient = HttpClient.newBuilder()
            .sslContext(insecureSslContext())
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /** Shared client (trusts the in-cluster API server cert) reused by exec WebSocket sessions. */
    public HttpClient httpClient() {
        return k8sHttpClient;
    }

    public String serviceAccountToken() throws java.io.IOException {
        return Files.readString(SA_TOKEN_PATH).trim();
    }

    public ApiExecutionResult executeK8sApiRequest(String method, String path, String body, String contentType) {
        return executeK8sApiRequest(method, path, body, contentType, null);
    }

    public ApiExecutionResult executeK8sApiRequest(String method, String path, String body, String contentType, String cookie) {
        String normalizedMethod = (method == null || method.isBlank()) ? "GET" : method.toUpperCase();
        String normalizedPath = (path == null || path.isBlank()) ? "/api/v1" : path;
        String normalizedContentType = (contentType == null || contentType.isBlank()) ? "application/json" : contentType;
        boolean isServiceProxy = normalizedPath.contains("/proxy");

        try {
            String token = Files.readString(SA_TOKEN_PATH).trim();

            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create("https://kubernetes.default.svc" + normalizedPath))
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", isServiceProxy ? "*/*" : "application/json")
                    .timeout(Duration.ofSeconds(30));

            if (body != null && !body.isBlank()) {
                reqBuilder.header("Content-Type", normalizedContentType);
            }
            if (cookie != null && !cookie.isBlank()) {
                reqBuilder.header("Cookie", cookie);
            }

            HttpRequest.BodyPublisher publisher = (body != null && !body.isBlank())
                    ? HttpRequest.BodyPublishers.ofString(body)
                    : HttpRequest.BodyPublishers.noBody();

            reqBuilder.method(normalizedMethod, publisher);

            HttpResponse<byte[]> response = k8sHttpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofByteArray());
            byte[] rawBytes = response.body() != null ? response.body() : new byte[0];
            String respContentType = response.headers().firstValue("content-type").orElse("");
            boolean isBinary = respContentType.startsWith("image/")
                    || respContentType.startsWith("font/")
                    || respContentType.contains("octet-stream")
                    || respContentType.contains("wasm");
            String textBody = isBinary ? "" : new String(rawBytes, StandardCharsets.UTF_8);
            return new ApiExecutionResult(response.statusCode(), textBody, rawBytes, respContentType);
        } catch (Exception ex) {
            log.error("K8S_API_REQUEST failed for path={}: {}", normalizedPath, ex.getMessage());
            String safeMsg = ex.getMessage() != null ? ex.getMessage().replace("\"", "'") : "Internal error";
            return new ApiExecutionResult(500, "{\"message\":\"" + safeMsg + "\"}");
        }
    }

    public HelmExecutionResult executeHelmCommand(
            String action,
            String releaseName,
            String namespace,
            String repoName,
            String repoUrl,
            String chart,
            String version,
            String timeout
    ) {
        String normalizedAction = (action == null || action.isBlank()) ? "INSTALL" : action.toUpperCase();
        String normalizedNamespace = (namespace == null || namespace.isBlank()) ? "default" : namespace;
        String normalizedTimeout = (timeout == null || timeout.isBlank()) ? "10m" : timeout;

        StringBuilder logs = new StringBuilder();
        try {
            if (releaseName == null || releaseName.isBlank()) {
                throw new IllegalArgumentException("releaseName is required");
            }

            if ("INSTALL".equals(normalizedAction)) {
                if (chart == null || chart.isBlank()) {
                    throw new IllegalArgumentException("chart is required for INSTALL");
                }
                if (repoName != null && !repoName.isBlank() && repoUrl != null && !repoUrl.isBlank()) {
                    logs.append(runLocalHelm(List.of("helm", "repo", "add", repoName, repoUrl))).append("\n");
                    logs.append(runLocalHelm(List.of("helm", "repo", "update"))).append("\n");
                }
                List<String> cmd = new ArrayList<>(List.of(
                        "helm", "upgrade", "--install", releaseName, chart,
                        "--namespace", normalizedNamespace,
                        "--create-namespace",
                        "--wait",
                        "--timeout", normalizedTimeout
                ));
                if (version != null && !version.isBlank()) {
                    cmd.add("--version");
                    cmd.add(version);
                }
                logs.append(runLocalHelm(cmd));
            } else if ("UNINSTALL".equals(normalizedAction)) {
                logs.append(runLocalHelm(List.of(
                        "helm", "uninstall", releaseName,
                        "--namespace", normalizedNamespace,
                        "--wait",
                        "--timeout", normalizedTimeout
                )));
            } else {
                throw new IllegalArgumentException("Unsupported helm action: " + normalizedAction);
            }

            return new HelmExecutionResult(true, logs.toString().trim());
        } catch (Exception ex) {
            log.error("HELM_COMMAND failed (action={}, release={}): {}", normalizedAction, releaseName, ex.getMessage());
            String msgOut = logs.length() > 0 ? logs + "\n" + ex.getMessage() : String.valueOf(ex.getMessage());
            return new HelmExecutionResult(false, msgOut);
        }
    }

    private String runLocalHelm(List<String> cmd) throws Exception {
        log.info("Executing in-cluster: {}", String.join(" ", cmd));
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new IllegalStateException("Helm exited with code " + exitCode + ": " + output);
        }
        return output;
    }

    private SSLContext insecureSslContext() {
        try {
            var trustAll = new X509TrustManager() {
                public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                public void checkClientTrusted(X509Certificate[] c, String a) {}
                public void checkServerTrusted(X509Certificate[] c, String a) {}
            };
            var sc = SSLContext.getInstance("TLS");
            sc.init(null, new TrustManager[]{trustAll}, new SecureRandom());
            return sc;
        } catch (Exception ex) {
            throw new RuntimeException("Failed to create insecure SSL context", ex);
        }
    }
}
