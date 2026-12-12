package co.istad.provisioner.dataaccess.repository;

import co.istad.provisioner.dataaccess.entity.ProvisionedClusterJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProvisionedClusterJpaRepository extends JpaRepository<ProvisionedClusterJpaEntity, UUID> {
    Optional<ProvisionedClusterJpaEntity> findByClusterId(UUID clusterId);
    List<ProvisionedClusterJpaEntity> findAllByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);
}
