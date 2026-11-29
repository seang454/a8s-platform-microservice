package co.istad.git.dataaccess.repository;

import co.istad.git.dataaccess.entity.GitIntegrationJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface GitIntegrationJpaRepository extends JpaRepository<GitIntegrationJpaEntity, UUID> {
    List<GitIntegrationJpaEntity> findAllByWorkspaceId(UUID workspaceId);
    List<GitIntegrationJpaEntity> findAllByUserUuid(UUID userUuid);
}
