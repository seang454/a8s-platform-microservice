package co.istad.git.service;

import co.istad.git.domain.model.GitProviderConnection;
import co.istad.git.domain.model.GitProviderRepositoryItem;
import co.istad.git.service.port.input.GitProviderAccountUseCase;
import co.istad.git.service.port.output.GitProviderApiPort;
import co.istad.git.service.port.output.UserGitConnectionRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class GitProviderAccountServiceImpl implements GitProviderAccountUseCase {

    private final UserGitConnectionRepositoryPort connectionRepository;
    private final GitProviderApiPort providerApiPort;

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getProviderState(UUID userUuid, String rawProvider) {
        String provider = normalizeProvider(rawProvider);
        if (userUuid == null) {
            return connectRequired(provider, "Sign in to connect " + provider + ".");
        }

        Optional<GitProviderConnection> existing = connectionRepository.findByUserAndProvider(userUuid, provider);
        if (existing.isEmpty()) {
            return connectRequired(provider, "Connect " + provider + " to load repositories for this workspace.");
        }

        GitProviderConnection conn = existing.get();
        try {
            if ("github".equals(provider)) {
                if (conn.getInstallationId() == null || conn.getInstallationId().isBlank()) {
                    return connectRequired(provider, "Install the GitHub App to grant repository access.");
                }
                if (!providerApiPort.isGithubAppConfigured()) {
                    Map<String, Object> res = new LinkedHashMap<>();
                    res.put("status", "ready");
                    res.put("repositories", List.of());
                    res.put("totalCount", 0);
                    res.put("hasMore", false);
                    res.put("accessLevel", conn.getAccessLevel() != null ? conn.getAccessLevel() : "private");
                    res.put("privateAccessAvailable", true);
                    res.put("message", "GitHub App connected (configure GITHUB_APP_ID and GITHUB_APP_PRIVATE_KEY on git-integration-service to list repositories).");
                    return res;
                }
                List<GitProviderRepositoryItem> repos = providerApiPort.listGithubInstallationRepositories(conn.getInstallationId());
                return readyResponse(repos, conn.getAccessLevel());
            }

            if (conn.getAccessToken() == null || conn.getAccessToken().isBlank()) {
                return connectRequired(provider, "Connect GitLab to load repositories for this workspace.");
            }
            List<GitProviderRepositoryItem> projects = providerApiPort.listGitlabProjects(conn.getAccessToken());
            return readyResponse(projects, conn.getAccessLevel());
        } catch (Exception ex) {
            log.warn("Failed to load {} repositories for user {}: {}", provider, userUuid, ex.getMessage());
            return connectRequired(provider, "Reconnect " + provider + " (" + ex.getMessage() + ").");
        }
    }

    @Override
    @Transactional
    public Map<String, Object> connectProvider(
            UUID userUuid,
            String rawProvider,
            String installationId,
            String code,
            String redirectUri,
            String accessLevel
    ) {
        String provider = normalizeProvider(rawProvider);
        String resolvedAccess = "public".equalsIgnoreCase(accessLevel) ? "public" : "private";
        Instant now = Instant.now();

        if ("github".equals(provider)) {
            if (installationId != null && !installationId.isBlank()) {
                GitProviderConnection conn = connectionRepository.findByUserAndProvider(userUuid, provider)
                        .orElseGet(() -> GitProviderConnection.builder()
                                .id(UUID.randomUUID())
                                .userUuid(userUuid)
                                .provider(provider)
                                .createdAt(now)
                                .build());
                conn.setInstallationId(installationId.trim());
                conn.setAccessLevel(resolvedAccess);
                conn.setUpdatedAt(now);
                connectionRepository.save(conn);

                Map<String, Object> res = new LinkedHashMap<>();
                res.put("status", "connected");
                res.put("provider", provider);
                res.put("installationId", conn.getInstallationId());
                return res;
            }

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("status", "redirect");
            res.put("provider", provider);
            res.put("url", providerApiPort.buildGithubInstallUrl());
            return res;
        }

        // GitLab OAuth
        if (code != null && !code.isBlank()) {
            GitProviderConnection exchanged = providerApiPort.exchangeGitlabCode(userUuid, code.trim(), redirectUri);
            GitProviderConnection conn = connectionRepository.findByUserAndProvider(userUuid, provider)
                    .orElseGet(() -> GitProviderConnection.builder()
                            .id(UUID.randomUUID())
                            .userUuid(userUuid)
                            .provider(provider)
                            .createdAt(now)
                            .build());
            conn.setAccessToken(exchanged.getAccessToken());
            conn.setRefreshToken(exchanged.getRefreshToken());
            conn.setAccountLogin(exchanged.getAccountLogin());
            conn.setAccessLevel(resolvedAccess);
            conn.setUpdatedAt(now);
            connectionRepository.save(conn);

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("status", "connected");
            res.put("provider", provider);
            return res;
        }

        if (!providerApiPort.isGitlabConfigured()) {
            throw new IllegalStateException("GitLab OAuth is not configured on git-integration-service (missing GITLAB_CLIENT_ID / GITLAB_CLIENT_SECRET).");
        }

        String state = UUID.randomUUID().toString();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("status", "redirect");
        res.put("provider", provider);
        res.put("url", providerApiPort.buildGitlabAuthorizeUrl(redirectUri, state));
        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getProviderAccessToken(UUID userUuid, String rawProvider) {
        String provider = normalizeProvider(rawProvider);
        if (userUuid == null) {
            return Map.of("status", "unauthorized", "provider", provider);
        }
        Optional<GitProviderConnection> existing = connectionRepository.findByUserAndProvider(userUuid, provider);
        if (existing.isEmpty()) {
            return Map.of("status", "connect-required", "provider", provider);
        }
        GitProviderConnection conn = existing.get();
        if ("github".equals(provider)) {
            if (conn.getInstallationId() == null || conn.getInstallationId().isBlank() || !providerApiPort.isGithubAppConfigured()) {
                return Map.of("status", "connect-required", "provider", provider);
            }
            String token = providerApiPort.createGithubInstallationToken(conn.getInstallationId());
            return Map.of("status", "ready", "provider", provider, "accessToken", token);
        }
        if (conn.getAccessToken() == null || conn.getAccessToken().isBlank()) {
            return Map.of("status", "connect-required", "provider", provider);
        }
        return Map.of("status", "ready", "provider", provider, "accessToken", conn.getAccessToken());
    }

    @Override
    @Transactional
    public void disconnectProvider(UUID userUuid, String rawProvider) {
        if (userUuid != null) {
            connectionRepository.deleteByUserAndProvider(userUuid, normalizeProvider(rawProvider));
        }
    }

    private Map<String, Object> readyResponse(List<GitProviderRepositoryItem> repos, String accessLevel) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("status", "ready");
        res.put("repositories", repos);
        res.put("totalCount", repos.size());
        res.put("hasMore", false);
        res.put("accessLevel", accessLevel != null ? accessLevel : "private");
        res.put("privateAccessAvailable", true);
        return res;
    }

    private Map<String, Object> connectRequired(String provider, String message) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("status", "connect-required");
        res.put("repositories", List.of());
        res.put("totalCount", 0);
        res.put("hasMore", false);
        res.put("message", message);
        res.put("provider", provider);
        return res;
    }

    private String normalizeProvider(String raw) {
        String p = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (!"github".equals(p) && !"gitlab".equals(p)) {
            throw new IllegalArgumentException("Unsupported git provider: " + raw);
        }
        return p;
    }
}
