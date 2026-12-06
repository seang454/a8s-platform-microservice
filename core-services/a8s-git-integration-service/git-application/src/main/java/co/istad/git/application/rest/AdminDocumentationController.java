package co.istad.git.application.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Admin Documentation CMS API for a8s-admin -> a8s-documentation (https://github.com/seang454/a8s-document).
 * Supports both GitHub Contents API (when docs.github-token is configured) and local repo checkout fallback,
 * plus Jenkins or local Nextra+Pagefind publish with progressive log streaming.
 */
@RestController
@RequestMapping("/api/v1/admin/documentation")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class AdminDocumentationController {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Value("${docs.github-owner:seang454}")
    private String githubOwner;

    @Value("${docs.github-repo:a8s-document}")
    private String githubRepo;

    @Value("${docs.github-branch:main}")
    private String githubBranch;

    @Value("${docs.content-root:src/content}")
    private String contentRoot;

    @Value("${docs.github-token:}")
    private String githubToken;

    @Value("${docs.local-repo-path:}")
    private String localRepoPath;

    @Value("${docs.jenkins-url:}")
    private String jenkinsUrl;

    @Value("${docs.jenkins-job:a8s-documentation}")
    private String jenkinsJob;

    @Value("${docs.jenkins-user:}")
    private String jenkinsUser;

    @Value("${docs.jenkins-token:}")
    private String jenkinsToken;

    private final StringBuilder publishLogBuffer = new StringBuilder();
    private final AtomicBoolean publishRunning = new AtomicBoolean(false);
    private volatile String lastPublishStatus = "IDLE";

    public record DocumentationUpdateRequest(
            String path,
            String content,
            String sha,
            String message
    ) {}

    @GetMapping("/files")
    public ResponseEntity<?> listFiles(@RequestParam(value = "path", defaultValue = "") String path) {
        String normalized = normalizeRepoPath(path);
        if (normalized == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid path"));
        }

        if (useGitHubApi()) {
            return listFilesFromGitHub(normalized);
        }
        return listFilesLocally(normalized);
    }

    @GetMapping("/content")
    public ResponseEntity<?> getContent(@RequestParam("path") String path) {
        String normalized = normalizeRepoPath(path);
        if (normalized == null || normalized.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid path"));
        }

        if (useGitHubApi()) {
            return getContentFromGitHub(normalized);
        }
        return getContentLocally(normalized);
    }

    @PutMapping("/content")
    public ResponseEntity<?> updateContent(@RequestBody DocumentationUpdateRequest request) {
        if (request == null || request.path() == null || request.path().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "path is required"));
        }
        String normalized = normalizeRepoPath(request.path());
        if (normalized == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid path"));
        }
        String content = request.content() != null ? request.content() : "";
        String commitMessage = (request.message() != null && !request.message().isBlank())
                ? request.message().trim()
                : "docs: update " + normalized;

        if (useGitHubApi()) {
            ResponseEntity<?> ghResult = putContentToGitHub(normalized, content, request.sha(), commitMessage);
            if (ghResult.getStatusCode().is2xxSuccessful()) {
                writeLocalIfPresent(normalized, content);
            }
            return ghResult;
        }
        return putContentLocally(normalized, content);
    }

    @DeleteMapping("/content")
    public ResponseEntity<?> deleteContent(
            @RequestParam("path") String path,
            @RequestParam(value = "sha", required = false, defaultValue = "") String sha,
            @RequestParam(value = "message", required = false, defaultValue = "") String message
    ) {
        String normalized = normalizeRepoPath(path);
        if (normalized == null || normalized.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid path"));
        }
        String commitMessage = !message.isBlank() ? message.trim() : "docs: delete " + normalized;

        if (useGitHubApi()) {
            ResponseEntity<?> ghResult = deleteContentFromGitHub(normalized, sha, commitMessage);
            if (ghResult.getStatusCode().is2xxSuccessful()) {
                deleteLocalIfPresent(normalized);
            }
            return ghResult;
        }
        return deleteContentLocally(normalized);
    }

    @PostMapping("/publish")
    public ResponseEntity<?> triggerPublish() {
        if (jenkinsUrl != null && !jenkinsUrl.isBlank()) {
            return triggerJenkinsPublish();
        }
        if (!publishRunning.compareAndSet(false, true)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "A documentation publish build is already running."));
        }
        synchronized (publishLogBuffer) {
            publishLogBuffer.setLength(0);
            publishLogBuffer.append("[").append(Instant.now()).append("] Starting documentation publish...\n");
        }
        lastPublishStatus = "RUNNING";

        Thread.startVirtualThread(this::runLocalPublishPipeline);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/publish/logs")
    public ResponseEntity<Map<String, Object>> getPublishLogs(
            @RequestParam(value = "start", defaultValue = "0") int start
    ) {
        String chunk;
        int nextStart;
        synchronized (publishLogBuffer) {
            int safeStart = Math.max(0, Math.min(start, publishLogBuffer.length()));
            chunk = publishLogBuffer.substring(safeStart);
            nextStart = publishLogBuffer.length();
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("text", chunk);
        resp.put("logs", chunk);
        resp.put("nextStart", nextStart);
        resp.put("hasMore", publishRunning.get());
        resp.put("building", publishRunning.get());
        resp.put("status", lastPublishStatus);
        return ResponseEntity.ok(resp);
    }

    // ==================== GitHub Contents API Implementation ====================

    private boolean useGitHubApi() {
        return githubToken != null && !githubToken.isBlank();
    }

    private String toGitHubContentPath(String relativePath) {
        String root = contentRoot != null ? contentRoot.replaceAll("^/+|/+$", "") : "src/content";
        if (relativePath == null || relativePath.isBlank()) {
            return root;
        }
        String clean = relativePath.replaceAll("^/+", "");
        if (clean.equals(root) || clean.startsWith(root + "/")) {
            return clean;
        }
        return root + "/" + clean;
    }

    private ResponseEntity<?> listFilesFromGitHub(String relativePath) {
        try {
            String ghPath = toGitHubContentPath(relativePath);
            String url = "https://api.github.com/repos/" + githubOwner + "/" + githubRepo
                    + "/contents/" + encodePathSegments(ghPath)
                    + "?ref=" + URLEncoder.encode(githubBranch, StandardCharsets.UTF_8);

            HttpResponse<String> resp = sendGitHubRequest("GET", url, null);
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                return ResponseEntity.status(resp.statusCode()).body(resp.body());
            }
            JsonNode root = objectMapper.readTree(resp.body());
            List<Map<String, Object>> items = new ArrayList<>();
            if (root.isArray()) {
                for (JsonNode n : root) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("name", n.path("name").asText(""));
                    item.put("path", stripContentRoot(n.path("path").asText("")));
                    item.put("type", "dir".equalsIgnoreCase(n.path("type").asText()) ? "dir" : "file");
                    item.put("sha", n.path("sha").asText(""));
                    item.put("size", n.path("size").asLong(0));
                    item.put("download_url", n.path("download_url").asText(""));
                    items.add(item);
                }
            }
            return ResponseEntity.ok(items);
        } catch (Exception ex) {
            log.error("Failed to list GitHub docs files: {}", ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("message", ex.getMessage()));
        }
    }

    private ResponseEntity<?> getContentFromGitHub(String relativePath) {
        try {
            String ghPath = toGitHubContentPath(relativePath);
            String url = "https://api.github.com/repos/" + githubOwner + "/" + githubRepo
                    + "/contents/" + encodePathSegments(ghPath)
                    + "?ref=" + URLEncoder.encode(githubBranch, StandardCharsets.UTF_8);

            HttpResponse<String> resp = sendGitHubRequest("GET", url, null);
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                return ResponseEntity.status(resp.statusCode()).body(resp.body());
            }
            JsonNode n = objectMapper.readTree(resp.body());
            String base64 = n.path("content").asText("").replaceAll("\\s+", "");
            String decoded = base64.isEmpty() ? "" : new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("name", n.path("name").asText(""));
            result.put("path", stripContentRoot(n.path("path").asText("")));
            result.put("sha", n.path("sha").asText(""));
            result.put("content", base64);
            result.put("decodedContent", decoded);
            result.put("encoding", n.path("encoding").asText("base64"));
            return ResponseEntity.ok(result);
        } catch (Exception ex) {
            log.error("Failed to fetch GitHub docs content: {}", ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("message", ex.getMessage()));
        }
    }

    private ResponseEntity<?> putContentToGitHub(String relativePath, String content, String sha, String message) {
        try {
            String ghPath = toGitHubContentPath(relativePath);
            String url = "https://api.github.com/repos/" + githubOwner + "/" + githubRepo
                    + "/contents/" + encodePathSegments(ghPath);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("message", message);
            payload.put("content", Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.UTF_8)));
            payload.put("branch", githubBranch);
            if (sha != null && !sha.isBlank()) {
                payload.put("sha", sha.trim());
            }

            HttpResponse<String> resp = sendGitHubRequest("PUT", url, objectMapper.writeValueAsString(payload));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                return ResponseEntity.status(resp.statusCode()).body(resp.body());
            }
            return ResponseEntity.noContent().build();
        } catch (Exception ex) {
            log.error("Failed to update GitHub docs content: {}", ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("message", ex.getMessage()));
        }
    }

    private ResponseEntity<?> deleteContentFromGitHub(String relativePath, String sha, String message) {
        try {
            String ghPath = toGitHubContentPath(relativePath);
            String url = "https://api.github.com/repos/" + githubOwner + "/" + githubRepo
                    + "/contents/" + encodePathSegments(ghPath);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("message", message);
            payload.put("sha", sha);
            payload.put("branch", githubBranch);

            HttpResponse<String> resp = sendGitHubRequest("DELETE", url, objectMapper.writeValueAsString(payload));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                return ResponseEntity.status(resp.statusCode()).body(resp.body());
            }
            return ResponseEntity.noContent().build();
        } catch (Exception ex) {
            log.error("Failed to delete GitHub docs content: {}", ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("message", ex.getMessage()));
        }
    }

    private HttpResponse<String> sendGitHubRequest(String method, String url, String jsonBody) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "a8s-git-integration-service");

        if (githubToken != null && !githubToken.isBlank()) {
            builder.header("Authorization", "Bearer " + githubToken.trim());
        }
        if (jsonBody != null) {
            builder.header("Content-Type", "application/json");
            builder.method(method, HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    // ==================== Local Checkout Fallback ====================

    private Path resolveLocalContentDir() {
        if (localRepoPath == null || localRepoPath.isBlank()) {
            return null;
        }
        return Path.of(localRepoPath).resolve(contentRoot).toAbsolutePath().normalize();
    }

    private Path resolveSafeLocalPath(String relativePath) {
        Path base = resolveLocalContentDir();
        if (base == null) return null;
        String clean = stripContentRoot(relativePath);
        Path target = clean.isBlank() ? base : base.resolve(clean).normalize();
        return target.startsWith(base) ? target : null;
    }

    private ResponseEntity<?> listFilesLocally(String relativePath) {
        Path dir = resolveSafeLocalPath(relativePath);
        if (dir == null || !Files.isDirectory(dir)) {
            return ResponseEntity.ok(List.of());
        }
        Path base = resolveLocalContentDir();
        try (var stream = Files.list(dir)) {
            List<Map<String, Object>> list = stream
                    .sorted(Comparator.comparing((Path p) -> !Files.isDirectory(p))
                            .thenComparing(p -> p.getFileName().toString().toLowerCase()))
                    .map(p -> {
                        boolean isDir = Files.isDirectory(p);
                        String rel = base.relativize(p).toString().replace("\\", "/");
                        long size = 0;
                        String sha = "";
                        if (!isDir) {
                            try {
                                byte[] bytes = Files.readAllBytes(p);
                                size = bytes.length;
                                sha = sha1Hex(bytes);
                            } catch (Exception ignored) {}
                        }
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("name", p.getFileName().toString());
                        item.put("path", rel);
                        item.put("type", isDir ? "dir" : "file");
                        item.put("sha", sha);
                        item.put("size", size);
                        item.put("download_url", "");
                        return item;
                    })
                    .toList();
            return ResponseEntity.ok(list);
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", ex.getMessage()));
        }
    }

    private ResponseEntity<?> getContentLocally(String relativePath) {
        Path file = resolveSafeLocalPath(relativePath);
        if (file == null || !Files.isRegularFile(file)) {
            return ResponseEntity.notFound().build();
        }
        try {
            byte[] bytes = Files.readAllBytes(file);
            String decoded = new String(bytes, StandardCharsets.UTF_8);
            String encoded = Base64.getEncoder().encodeToString(bytes);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("name", file.getFileName().toString());
            result.put("path", stripContentRoot(relativePath));
            result.put("sha", sha1Hex(bytes));
            result.put("content", encoded);
            result.put("decodedContent", decoded);
            result.put("encoding", "base64");
            return ResponseEntity.ok(result);
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", ex.getMessage()));
        }
    }

    private ResponseEntity<?> putContentLocally(String relativePath, String content) {
        Path file = resolveSafeLocalPath(relativePath);
        if (file == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Local docs path not configured or invalid"));
        }
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.writeString(file, content, StandardCharsets.UTF_8);
            return ResponseEntity.noContent().build();
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", ex.getMessage()));
        }
    }

    private ResponseEntity<?> deleteContentLocally(String relativePath) {
        Path file = resolveSafeLocalPath(relativePath);
        if (file == null || !Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }
        try {
            Files.deleteIfExists(file);
            return ResponseEntity.noContent().build();
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", ex.getMessage()));
        }
    }

    private void writeLocalIfPresent(String relativePath, String content) {
        try {
            Path file = resolveSafeLocalPath(relativePath);
            if (file != null && file.getParent() != null) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, content, StandardCharsets.UTF_8);
            }
        } catch (Exception ignored) {}
    }

    private void deleteLocalIfPresent(String relativePath) {
        try {
            Path file = resolveSafeLocalPath(relativePath);
            if (file != null) Files.deleteIfExists(file);
        } catch (Exception ignored) {}
    }

    // ==================== Publish Pipelines (Jenkins / Local Nextra) ====================

    private ResponseEntity<?> triggerJenkinsPublish() {
        try {
            String base = jenkinsUrl.replaceAll("/+$", "");
            String url = base + "/job/" + URLEncoder.encode(jenkinsJob, StandardCharsets.UTF_8) + "/build";
            HttpRequest.Builder req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.noBody());
            if (jenkinsUser != null && !jenkinsUser.isBlank() && jenkinsToken != null && !jenkinsToken.isBlank()) {
                String auth = Base64.getEncoder().encodeToString((jenkinsUser + ":" + jenkinsToken).getBytes(StandardCharsets.UTF_8));
                req.header("Authorization", "Basic " + auth);
            }
            HttpResponse<String> resp = httpClient.send(req.build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                appendPublishLog("Triggered Jenkins job '" + jenkinsJob + "' (HTTP " + resp.statusCode() + ").");
                lastPublishStatus = "TRIGGERED";
                return ResponseEntity.noContent().build();
            }
            return ResponseEntity.status(resp.statusCode()).body(resp.body());
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("message", ex.getMessage()));
        }
    }

    private void runLocalPublishPipeline() {
        try {
            if (localRepoPath == null || localRepoPath.isBlank() || !Files.isDirectory(Path.of(localRepoPath))) {
                appendPublishLog("No local docs repo configured; GitHub commits already pushed to "
                        + githubOwner + "/" + githubRepo + " (" + githubBranch + ").");
                lastPublishStatus = "SUCCESS";
                return;
            }
            boolean isWin = System.getProperty("os.name", "").toLowerCase().contains("win");
            ProcessBuilder pb = isWin
                    ? new ProcessBuilder("cmd.exe", "/c", "npm run build")
                    : new ProcessBuilder("sh", "-c", "npm run build");
            pb.directory(Path.of(localRepoPath).toFile());
            pb.redirectErrorStream(true);
            appendPublishLog("Running `npm run build` (Nextra + Pagefind) in " + localRepoPath + "...");
            Process proc = pb.start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    appendPublishLog(line);
                }
            }
            int code = proc.waitFor();
            lastPublishStatus = code == 0 ? "SUCCESS" : "FAILED";
            appendPublishLog("Publish build finished with exit code " + code + " (" + lastPublishStatus + ").");
        } catch (Exception ex) {
            lastPublishStatus = "FAILED";
            appendPublishLog("ERROR: " + ex.getMessage());
        } finally {
            publishRunning.set(false);
        }
    }

    private void appendPublishLog(String line) {
        synchronized (publishLogBuffer) {
            publishLogBuffer.append(line).append("\n");
        }
    }

    private String normalizeRepoPath(String raw) {
        if (raw == null) return "";
        String cleaned = raw.replace("\\", "/").replaceAll("^/+|/+$", "");
        if (cleaned.contains("..")) return null;
        return cleaned;
    }

    private String stripContentRoot(String fullPath) {
        if (fullPath == null) return "";
        String root = contentRoot != null ? contentRoot.replaceAll("^/+|/+$", "") : "src/content";
        String clean = fullPath.replace("\\", "/").replaceAll("^/+", "");
        if (clean.equals(root)) return "";
        if (clean.startsWith(root + "/")) return clean.substring(root.length() + 1);
        return clean;
    }

    private String encodePathSegments(String path) {
        return Arrays.stream(path.split("/"))
                .filter(s -> !s.isBlank())
                .map(s -> URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20"))
                .reduce((a, b) -> a + "/" + b)
                .orElse("");
    }

    private String sha1Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
