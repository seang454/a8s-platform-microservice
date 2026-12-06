package co.istad.dbaas.infrastructure.k8s.adapter;

import co.istad.dbaas.infrastructure.k8s.config.GitOpsProperties;
import co.istad.dbaas.service.port.output.GitOpsRepositoryPort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Infrastructure Adapter implementing GitOpsRepositoryPort via the GitHub REST Contents API.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class GitHubGitOpsRepositoryAdapter implements GitOpsRepositoryPort {

    private static final Pattern GITHUB_REPO_PATTERN =
            Pattern.compile("github\\.com[:/]([^/]+)/([^/.]+?)(?:\\.git)?/?$");

    private final GitOpsProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Override
    public String commitFile(String filePath, String content, String commitMessage) {
        String token = properties.getGithubToken();
        if (!StringUtils.hasText(token)) {
            throw new IllegalStateException(
                    "GITOPS_GITHUB_TOKEN is not configured on dbaas-command. "
                            + "Set GITOPS_GITHUB_TOKEN (fine-grained GitHub PAT with Contents: Read and write on "
                            + properties.getRepoUrl() + ") and restart dbaas-command.");
        }

        String[] ownerRepo = parseOwnerRepo(properties.getRepoUrl());
        String branch = StringUtils.hasText(properties.getDefaultRevision()) ? properties.getDefaultRevision() : "master";
        String apiBase = properties.getGithubApiUrl().replaceAll("/+$", "");
        String encodedPath = encodePathSegments(filePath);
        String contentsUrl = String.format("%s/repos/%s/%s/contents/%s", apiBase, ownerRepo[0], ownerRepo[1], encodedPath);

        try {
            String existingSha = fetchExistingFileSha(contentsUrl, branch, token);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("message", commitMessage);
            body.put("content", Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.UTF_8)));
            body.put("branch", branch);
            if (StringUtils.hasText(existingSha)) {
                body.put("sha", existingSha);
            }

            HttpRequest putReq = HttpRequest.newBuilder()
                    .uri(URI.create(contentsUrl))
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer " + token.trim())
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(putReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException(
                        "GitHub Contents API returned HTTP " + response.statusCode() + ": " + response.body());
            }

            JsonNode root = objectMapper.readTree(response.body());
            String commitSha = root.path("commit").path("sha").asText("");
            log.info("Committed GitOps values '{}' to {}/{} (branch: {}, commit: {})",
                    filePath, ownerRepo[0], ownerRepo[1], branch, commitSha);
            return commitSha;
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to push GitOps values to GitHub: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void deleteFile(String filePath, String commitMessage) {
        String token = properties.getGithubToken();
        if (!StringUtils.hasText(token)) {
            log.warn("Skipping GitHub delete for '{}' because GITOPS_GITHUB_TOKEN is not set", filePath);
            return;
        }

        String[] ownerRepo = parseOwnerRepo(properties.getRepoUrl());
        String branch = StringUtils.hasText(properties.getDefaultRevision()) ? properties.getDefaultRevision() : "master";
        String apiBase = properties.getGithubApiUrl().replaceAll("/+$", "");
        String encodedPath = encodePathSegments(filePath);
        String contentsUrl = String.format("%s/repos/%s/%s/contents/%s", apiBase, ownerRepo[0], ownerRepo[1], encodedPath);

        try {
            String existingSha = fetchExistingFileSha(contentsUrl, branch, token);
            if (!StringUtils.hasText(existingSha)) {
                return;
            }

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("message", commitMessage);
            body.put("sha", existingSha);
            body.put("branch", branch);

            HttpRequest deleteReq = HttpRequest.newBuilder()
                    .uri(URI.create(contentsUrl))
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer " + token.trim())
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .header("Content-Type", "application/json")
                    .method("DELETE", HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(deleteReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("Deleted GitOps values '{}' from {}/{}", filePath, ownerRepo[0], ownerRepo[1]);
            } else {
                log.warn("GitHub delete returned HTTP {} for '{}': {}", response.statusCode(), filePath, response.body());
            }
        } catch (Exception ex) {
            log.warn("Failed to delete '{}' from GitHub: {}", filePath, ex.getMessage());
        }
    }

    @Override
    public String getRepoUrl() { return properties.getRepoUrl(); }

    @Override
    public String getDefaultRevision() { return properties.getDefaultRevision(); }

    @Override
    public String getBlueprintsRepoUrl() { return properties.getBlueprintsRepoUrl(); }

    @Override
    public String getHaDbChartPath() { return properties.getHaDbChartPath(); }

    private String fetchExistingFileSha(String contentsUrl, String branch, String token) {
        try {
            HttpRequest getReq = HttpRequest.newBuilder()
                    .uri(URI.create(contentsUrl + "?ref=" + URLEncoder.encode(branch, StandardCharsets.UTF_8)))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer " + token.trim())
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(getReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 200) {
                JsonNode node = objectMapper.readTree(response.body());
                return node.path("sha").asText(null);
            }
        } catch (Exception ex) {
            log.debug("Checking existing file sha returned: {}", ex.getMessage());
        }
        return null;
    }

    private String[] parseOwnerRepo(String repoUrl) {
        Matcher matcher = GITHUB_REPO_PATTERN.matcher(repoUrl == null ? "" : repoUrl.trim());
        if (!matcher.find()) {
            throw new IllegalStateException("Cannot parse GitHub owner/repo from a8s.gitops.repo-url: " + repoUrl);
        }
        return new String[]{matcher.group(1), matcher.group(2)};
    }

    private String encodePathSegments(String path) {
        String[] segments = path.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < segments.length; i++) {
            if (i > 0) sb.append("/");
            sb.append(URLEncoder.encode(segments[i], StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return sb.toString();
    }
}
