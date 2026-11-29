package co.istad.cluster.dataaccess.repository;

import co.istad.cluster.dataaccess.entity.ClusterJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClusterJpaRepository extends JpaRepository<ClusterJpaEntity, UUID> {
    List<ClusterJpaEntity> findAllByWorkspaceId(UUID workspaceId);
    Optional<ClusterJpaEntity> findByAgentToken(String agentToken);
}
