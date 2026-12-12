package co.istad.git.service.port.output;

import co.istad.git.domain.model.GitProviderConnection;
import co.istad.git.domain.model.GitProviderRepositoryItem;

import java.util.List;
import java.util.UUID;

public interface GitProviderApiPort {
    boolean isGithubAppConfigured();
    String buildGithubInstallUrl();
    String createGithubInstallationToken(String installationId);
    List<GitProviderRepositoryItem> listGithubInstallationRepositories(String installationId);

    boolean isGitlabConfigured();
    String buildGitlabAuthorizeUrl(String redirectUri, String state);
    GitProviderConnection exchangeGitlabCode(UUID userUuid, String code, String redirectUri);
    List<GitProviderRepositoryItem> listGitlabProjects(String accessToken);
}
