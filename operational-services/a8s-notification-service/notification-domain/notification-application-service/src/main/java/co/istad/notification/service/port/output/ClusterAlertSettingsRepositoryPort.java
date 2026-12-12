package co.istad.notification.service.port.output;

import co.istad.notification.service.dto.ClusterAlertSettings;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClusterAlertSettingsRepositoryPort {

    Optional<ClusterAlertSettings> findByWorkspaceIdAndClusterId(UUID workspaceId, UUID clusterId);

    Optional<ClusterAlertSettings> findWorkspaceDefault(UUID workspaceId);

    List<ClusterAlertSettings> findAllByWorkspaceId(UUID workspaceId);

    ClusterAlertSettings save(ClusterAlertSettings settings);

    void deleteByClusterId(UUID clusterId);
}
