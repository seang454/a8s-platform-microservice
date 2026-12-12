package co.istad.git.dataaccess.adapter;

import co.istad.git.dataaccess.entity.UserGitConnectionJpaEntity;
import co.istad.git.dataaccess.repository.UserGitConnectionJpaRepository;
import co.istad.git.domain.model.GitProviderConnection;
import co.istad.git.service.port.output.UserGitConnectionRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class UserGitConnectionRepositoryAdapter implements UserGitConnectionRepositoryPort {

    private final UserGitConnectionJpaRepository repository;

    @Override
    @Transactional
    public GitProviderConnection save(GitProviderConnection c) {
        UserGitConnectionJpaEntity saved = repository.save(UserGitConnectionJpaEntity.builder()
                .id(c.getId())
                .userUuid(c.getUserUuid())
                .provider(c.getProvider())
                .installationId(c.getInstallationId())
                .accessToken(c.getAccessToken())
                .refreshToken(c.getRefreshToken())
                .accessLevel(c.getAccessLevel() != null ? c.getAccessLevel() : "private")
                .accountLogin(c.getAccountLogin())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build());
        return toDomain(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GitProviderConnection> findByUserAndProvider(UUID userUuid, String provider) {
        return repository.findByUserUuidAndProviderIgnoreCase(userUuid, provider).map(this::toDomain);
    }

    @Override
    @Transactional
    public void deleteByUserAndProvider(UUID userUuid, String provider) {
        repository.deleteByUserUuidAndProviderIgnoreCase(userUuid, provider);
    }

    private GitProviderConnection toDomain(UserGitConnectionJpaEntity e) {
        return GitProviderConnection.builder()
                .id(e.getId())
                .userUuid(e.getUserUuid())
                .provider(e.getProvider())
                .installationId(e.getInstallationId())
                .accessToken(e.getAccessToken())
                .refreshToken(e.getRefreshToken())
                .accessLevel(e.getAccessLevel())
                .accountLogin(e.getAccountLogin())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
