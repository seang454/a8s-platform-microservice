package co.istad.git.dataaccess.repository;

import co.istad.git.dataaccess.entity.UserGitConnectionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserGitConnectionJpaRepository extends JpaRepository<UserGitConnectionJpaEntity, UUID> {
    Optional<UserGitConnectionJpaEntity> findByUserUuidAndProviderIgnoreCase(UUID userUuid, String provider);
    void deleteByUserUuidAndProviderIgnoreCase(UUID userUuid, String provider);
}
