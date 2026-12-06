package co.istad.orchestrator.infrastructure.cicd.adapter;

import co.istad.orchestrator.infrastructure.cicd.config.ArgoCdProperties;
import co.istad.orchestrator.service.port.output.ArgoCdGitOpsDeploymentPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import javax.net.ssl.*;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@Slf4j
public class ArgoCdGitOpsDeploymentAdapter implements ArgoCdGitOpsDeploymentPort {

    private final ArgoCdProperties properties;
    private final RestTemplate restTemplate;

    public ArgoCdGitOpsDeploymentAdapter(ArgoCdProperties properties) {
        this.properties = properties;
        this.restTemplate = createRestTemplate(properties.isBypassSslVerification());
    }

    @Override
    public void deployOrSyncApplication(
            String applicationName,
            String targetClusterEndpoint,
            String namespace,
            String gitRepoUrl,
            String targetRevision,
            String path
    ) {
        if (!properties.isEnabled()) {
            log.info("ArgoCD GitOps deployment is disabled via config. Skipping sync for app: {}", applicationName);
            return;
        }

        String repo = StringUtils.hasText(gitRepoUrl) ? gitRepoUrl : properties.getDefaultRepoUrl();
        String revision = StringUtils.hasText(targetRevision) ? targetRevision : properties.getDefaultRevision();
        String targetNamespace = StringUtils.hasText(namespace) ? namespace : "default";
        String repoPath = StringUtils.hasText(path) ? path : ".";

        // Option 2 (argocd-agent hub-and-spoke):
        // If targetClusterEndpoint is a cluster agent name ("cluster-<uuid>") or a raw UUID,
        // place the Application in hub namespace "cluster-<uuid>" and target destination.name="cluster-<uuid>".
        String agentClusterName = resolveAgentClusterName(targetClusterEndpoint);
        String appNamespace = agentClusterName != null ? agentClusterName : "argocd";
        String destinationServer = agentClusterName == null
                ? (StringUtils.hasText(targetClusterEndpoint) ? targetClusterEndpoint : "https://kubernetes.default.svc")
                : null;

        try {
            boolean exists = checkIfAppExists(applicationName, appNamespace);
            if (!exists) {
                createApplication(applicationName, appNamespace, agentClusterName, destinationServer, targetNamespace, repo, revision, repoPath);
            }
            syncApplication(applicationName, appNamespace);
        } catch (Exception ex) {
            log.warn("ArgoCD GitOps application deployment dispatch failed: {}", ex.getMessage());
        }
    }

    private String resolveAgentClusterName(String targetClusterEndpoint) {
        if (!StringUtils.hasText(targetClusterEndpoint)) {
            return null;
        }
        String trimmed = targetClusterEndpoint.trim();
        if (trimmed.startsWith("cluster-")) {
            return trimmed;
        }
        // Raw UUID -> normalize to cluster-<uuid>
        if (trimmed.matches("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")) {
            return "cluster-" + trimmed;
        }
        return null;
    }

    private boolean checkIfAppExists(String applicationName, String appNamespace) {
        try {
            String url = properties.getServerUrl().replaceAll("/+$", "")
                    + "/api/v1/applications/" + applicationName
                    + "?appNamespace=" + appNamespace;
            HttpHeaders headers = buildHeaders();
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);
            return response.getStatusCode().is2xxSuccessful();
        } catch (HttpClientErrorException.NotFound ex) {
            return false;
        } catch (Exception ex) {
            log.debug("Checking application existence returned: {}", ex.getMessage());
            return false;
        }
    }

    private void createApplication(
            String name,
            String appNamespace,
            String destinationName,
            String destinationServer,
            String destinationNamespace,
            String repoUrl,
            String targetRevision,
            String path
    ) {
        String url = properties.getServerUrl().replaceAll("/+$", "") + "/api/v1/applications";

        Map<String, Object> source = new LinkedHashMap<>();
        source.put("repoURL", repoUrl);
        source.put("targetRevision", targetRevision);
        source.put("path", path);

        Map<String, Object> destination = new LinkedHashMap<>();
        if (StringUtils.hasText(destinationName)) {
            destination.put("name", destinationName);
        } else {
            destination.put("server", destinationServer);
        }
        destination.put("namespace", destinationNamespace);

        Map<String, Object> automated = new LinkedHashMap<>();
        automated.put("prune", true);
        automated.put("selfHeal", true);

        Map<String, Object> syncPolicy = new LinkedHashMap<>();
        syncPolicy.put("automated", automated);

        Map<String, Object> spec = new LinkedHashMap<>();
        spec.put("project", "default");
        spec.put("source", source);
        spec.put("destination", destination);
        spec.put("syncPolicy", syncPolicy);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("name", name);
        metadata.put("namespace", appNamespace);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("metadata", metadata);
        payload.put("spec", spec);

        HttpHeaders headers = buildHeaders();
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

        log.info("Creating ArgoCD application '{}/{}' targeting '{}' (namespace: {})",
                appNamespace, name, destinationName != null ? destinationName : destinationServer, destinationNamespace);
        restTemplate.postForEntity(url, entity, String.class);
    }

    private void syncApplication(String name, String appNamespace) {
        String url = properties.getServerUrl().replaceAll("/+$", "")
                + "/api/v1/applications/" + name + "/sync?appNamespace=" + appNamespace;
        HttpHeaders headers = buildHeaders();
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(Map.of(), headers);

        log.info("Triggering sync on ArgoCD application '{}/{}'", appNamespace, name);
        restTemplate.postForEntity(url, entity, String.class);
    }

    private HttpHeaders buildHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        if (StringUtils.hasText(properties.getToken())) {
            headers.setBearerAuth(properties.getToken());
        }
        return headers;
    }

    private RestTemplate createRestTemplate(boolean bypassSsl) {
        if (!bypassSsl) {
            return new RestTemplate();
        }
        try {
            TrustManager[] trustAllCerts = new TrustManager[]{
                    new X509TrustManager() {
                        public X509Certificate[] getAcceptedIssuers() { return null; }
                        public void checkClientTrusted(X509Certificate[] certs, String authType) {}
                        public void checkServerTrusted(X509Certificate[] certs, String authType) {}
                    }
            };
            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, trustAllCerts, new java.security.SecureRandom());

            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory() {
                @Override
                protected void prepareConnection(HttpURLConnection connection, String httpMethod) throws IOException {
                    if (connection instanceof HttpsURLConnection) {
                        ((HttpsURLConnection) connection).setSSLSocketFactory(sc.getSocketFactory());
                        ((HttpsURLConnection) connection).setHostnameVerifier((hostname, session) -> true);
                    }
                    super.prepareConnection(connection, httpMethod);
                }
            };
            return new RestTemplate(factory);
        } catch (Exception e) {
            log.error("Failed to create SSL-bypassing RestTemplate for ArgoCD GitOps client", e);
            return new RestTemplate();
        }
    }
}
