package co.istad.notification.dataaccess.repository;

import co.istad.notification.dataaccess.entity.ClusterAlertSettingsJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClusterAlertSettingsJpaRepository extends JpaRepository<ClusterAlertSettingsJpaEntity, UUID> {

    Optional<ClusterAlertSettingsJpaEntity> findByWorkspaceIdAndClusterId(UUID workspaceId, UUID clusterId);

    Optional<ClusterAlertSettingsJpaEntity> findByWorkspaceIdAndClusterIdIsNull(UUID workspaceId);

    List<ClusterAlertSettingsJpaEntity> findAllByWorkspaceId(UUID workspaceId);

    void deleteByClusterId(UUID clusterId);
}
