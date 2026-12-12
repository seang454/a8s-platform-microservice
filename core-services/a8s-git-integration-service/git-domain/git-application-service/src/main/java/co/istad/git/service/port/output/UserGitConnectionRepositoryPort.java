package co.istad.git.service.port.output;

import co.istad.git.domain.model.GitProviderConnection;

import java.util.Optional;
import java.util.UUID;

public interface UserGitConnectionRepositoryPort {
    GitProviderConnection save(GitProviderConnection connection);
    Optional<GitProviderConnection> findByUserAndProvider(UUID userUuid, String provider);
    void deleteByUserAndProvider(UUID userUuid, String provider);
}
