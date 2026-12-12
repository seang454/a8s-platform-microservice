package co.istad.git.infrastructure.providers;

import co.istad.git.domain.model.GitProviderConnection;
import co.istad.git.domain.model.GitProviderRepositoryItem;
import co.istad.git.service.port.output.GitProviderApiPort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class GitProviderApiAdapter implements GitProviderApiPort {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    @Value("${github.app-id:${GITHUB_APP_ID:}}")
    private String githubAppId;

    @Value("${github.app-slug:${GITHUB_APP_SLUG:a8s-access-seang454}}")
    private String githubAppSlug;

    @Value("${github.private-key:${GITHUB_APP_PRIVATE_KEY:}}")
    private String githubPrivateKeyInline;

    @Value("${github.private-key-path:${GITHUB_APP_PRIVATE_KEY_PATH:}}")
    private String githubPrivateKeyPath;

    @Value("${gitlab.client-id:${GITLAB_CLIENT_ID:}}")
    private String gitlabClientId;

    @Value("${gitlab.client-secret:${GITLAB_CLIENT_SECRET:}}")
    private String gitlabClientSecret;

    @Value("${gitlab.base-url:${GITLAB_OAUTH_BASE_URL:https://gitlab.com}}")
    private String gitlabBaseUrl;

    @Override
    public boolean isGithubAppConfigured() {
        return githubAppId != null && !githubAppId.isBlank() && !loadGithubPem().isBlank();
    }

    @Override
    public String buildGithubInstallUrl() {
        String slug = (githubAppSlug == null || githubAppSlug.isBlank()) ? "a8s-access-seang454" : githubAppSlug.trim();
        return "https://github.com/apps/" + slug + "/installations/new";
    }

    @Override
    public String createGithubInstallationToken(String installationId) {
        String appJwt = createGithubAppJwt();
        String tokenUrl = "https://api.github.com/app/installations/" + installationId.trim() + "/access_tokens";
        HttpRequest tokenReq = HttpRequest.newBuilder(URI.create(tokenUrl))
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer " + appJwt)
                .header("X-GitHub-Api-Version", "2022-11-28")
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        JsonNode tokenJson = sendJson(tokenReq, "GitHub installation token exchange failed");
        String installationToken = tokenJson.path("token").asText("");
        if (installationToken.isBlank()) {
            throw new IllegalStateException("GitHub did not return an installation access token.");
        }
        return installationToken;
    }

    @Override
    public List<GitProviderRepositoryItem> listGithubInstallationRepositories(String installationId) {
        String installationToken = createGithubInstallationToken(installationId);

        List<GitProviderRepositoryItem> result = new ArrayList<>();
        int maxPages = 10;
        for (int page = 1; page <= maxPages; page++) {
            HttpRequest reposReq = HttpRequest.newBuilder(
                            URI.create("https://api.github.com/installation/repositories?per_page=100&page=" + page))
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer " + installationToken)
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .GET()
                    .build();
            JsonNode reposJson = sendJson(reposReq, "Failed to list GitHub installation repositories");
            JsonNode arr = reposJson.path("repositories");
            if (!arr.isArray() || arr.isEmpty()) {
                break;
            }
            for (JsonNode r : arr) {
                result.add(new GitProviderRepositoryItem(
                        "github",
                        r.path("id").asText(null),
                        r.path("name").asText("Untitled repository"),
                        r.path("full_name").asText(null),
                        r.path("html_url").asText(null),
                        r.path("clone_url").asText(null),
                        r.path("default_branch").asText("main"),
                        r.path("private").asBoolean(true)
                ));
            }
            int totalCount = reposJson.path("total_count").asInt(-1);
            if (arr.size() < 100 || (totalCount > 0 && result.size() >= totalCount)) {
                break;
            }
        }
        return result;
    }

    @Override
    public boolean isGitlabConfigured() {
        return gitlabClientId != null && !gitlabClientId.isBlank()
                && gitlabClientSecret != null && !gitlabClientSecret.isBlank();
    }

    @Override
    public String buildGitlabAuthorizeUrl(String redirectUri, String state) {
        String base = gitlabBaseUrl.replaceAll("/+$", "");
        return base + "/oauth/authorize"
                + "?client_id=" + urlEncode(gitlabClientId.trim())
                + "&redirect_uri=" + urlEncode(redirectUri != null ? redirectUri : "")
                + "&response_type=code"
                + "&scope=" + urlEncode("read_api read_repository")
                + "&state=" + urlEncode(state);
    }

    @Override
    public GitProviderConnection exchangeGitlabCode(UUID userUuid, String code, String redirectUri) {
        if (!isGitlabConfigured()) {
            throw new IllegalStateException("GitLab OAuth is not configured on git-integration-service.");
        }
        String base = gitlabBaseUrl.replaceAll("/+$", "");
        String form = "client_id=" + urlEncode(gitlabClientId.trim())
                + "&client_secret=" + urlEncode(gitlabClientSecret.trim())
                + "&code=" + urlEncode(code)
                + "&grant_type=authorization_code"
                + "&redirect_uri=" + urlEncode(redirectUri != null ? redirectUri : "");
        HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/oauth/token"))
                .header("Accept", "application/json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        JsonNode json = sendJson(req, "GitLab OAuth token exchange failed");
        String accessToken = json.path("access_token").asText("");
        if (accessToken.isBlank()) {
            throw new IllegalStateException("GitLab did not return an access_token.");
        }
        return GitProviderConnection.builder()
                .userUuid(userUuid)
                .provider("gitlab")
                .accessToken(accessToken)
                .refreshToken(json.path("refresh_token").asText(null))
                .build();
    }

    @Override
    public List<GitProviderRepositoryItem> listGitlabProjects(String accessToken) {
        String base = gitlabBaseUrl.replaceAll("/+$", "");
        HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/api/v4/projects?membership=true&simple=true&per_page=100&order_by=last_activity_at&sort=desc"))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();
        JsonNode arr = sendJson(req, "Failed to list GitLab projects");
        List<GitProviderRepositoryItem> result = new ArrayList<>();
        if (arr.isArray()) {
            for (JsonNode p : arr) {
                String visibility = p.path("visibility").asText("private");
                result.add(new GitProviderRepositoryItem(
                        "gitlab",
                        p.path("id").asText(null),
                        p.path("name").asText("Untitled project"),
                        p.path("path_with_namespace").asText(null),
                        p.path("web_url").asText(null),
                        p.path("http_url_to_repo").asText(null),
                        p.path("default_branch").asText("main"),
                        !"public".equalsIgnoreCase(visibility)
                ));
            }
        }
        return result;
    }

    private JsonNode sendJson(HttpRequest req, String errorPrefix) {
        try {
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IllegalStateException(errorPrefix + " (HTTP " + resp.statusCode() + ")");
            }
            return objectMapper.readTree(resp.body());
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException(errorPrefix + ": " + ex.getMessage(), ex);
        }
    }

    private String loadGithubPem() {
        if (githubPrivateKeyInline != null && !githubPrivateKeyInline.isBlank()) {
            return githubPrivateKeyInline.replace("\\n", "\n");
        }
        if (githubPrivateKeyPath != null && !githubPrivateKeyPath.isBlank()) {
            try {
                return Files.readString(Path.of(githubPrivateKeyPath.trim()));
            } catch (IOException ex) {
                throw new IllegalStateException("Cannot read GITHUB_APP_PRIVATE_KEY_PATH: " + ex.getMessage(), ex);
            }
        }
        return "";
    }

    private String createGithubAppJwt() {
        String pem = loadGithubPem();
        if (githubAppId == null || githubAppId.isBlank() || pem.isBlank()) {
            throw new IllegalStateException("GITHUB_APP_ID and GITHUB_APP_PRIVATE_KEY must be configured.");
        }
        try {
            long now = Instant.now().getEpochSecond();
            String headerJson = "{\"alg\":\"RS256\",\"typ\":\"JWT\"}";
            String payloadJson = "{\"iat\":" + (now - 60) + ",\"exp\":" + (now + 540) + ",\"iss\":\"" + githubAppId.trim() + "\"}";
            Base64.Encoder b64Url = Base64.getUrlEncoder().withoutPadding();
            String signingInput = b64Url.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8))
                    + "."
                    + b64Url.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));

            PrivateKey privateKey = parseRsaPrivateKey(pem);
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initSign(privateKey);
            sig.update(signingInput.getBytes(StandardCharsets.UTF_8));
            return signingInput + "." + b64Url.encodeToString(sig.sign());
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign GitHub App JWT: " + ex.getMessage(), ex);
        }
    }

    private PrivateKey parseRsaPrivateKey(String pem) throws Exception {
        boolean isPkcs1 = pem.contains("BEGIN RSA PRIVATE KEY");
        String stripped = pem
                .replace("-----BEGIN RSA PRIVATE KEY-----", "")
                .replace("-----END RSA PRIVATE KEY-----", "")
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] der = Base64.getDecoder().decode(stripped);
        byte[] pkcs8 = isPkcs1 ? wrapPkcs1ToPkcs8(der) : der;
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
    }

    private byte[] wrapPkcs1ToPkcs8(byte[] pkcs1) {
        // ASN.1 PKCS#8 header for rsaEncryption (1.2.840.113549.1.1.1)
        byte[] version = {0x02, 0x01, 0x00};
        byte[] algId = {0x30, 0x0d, 0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x01, 0x01, 0x05, 0x00};
        byte[] octLen = derLength(pkcs1.length);
        int innerLen = version.length + algId.length + 1 + octLen.length + pkcs1.length;
        byte[] seqLen = derLength(innerLen);
        byte[] out = new byte[1 + seqLen.length + innerLen];
        int p = 0;
        out[p++] = 0x30;
        System.arraycopy(seqLen, 0, out, p, seqLen.length); p += seqLen.length;
        System.arraycopy(version, 0, out, p, version.length); p += version.length;
        System.arraycopy(algId, 0, out, p, algId.length); p += algId.length;
        out[p++] = 0x04;
        System.arraycopy(octLen, 0, out, p, octLen.length); p += octLen.length;
        System.arraycopy(pkcs1, 0, out, p, pkcs1.length);
        return out;
    }

    private byte[] derLength(int len) {
        if (len < 128) return new byte[]{(byte) len};
        if (len < 256) return new byte[]{(byte) 0x81, (byte) len};
        return new byte[]{(byte) 0x82, (byte) (len >> 8), (byte) len};
    }

    private String urlEncode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
