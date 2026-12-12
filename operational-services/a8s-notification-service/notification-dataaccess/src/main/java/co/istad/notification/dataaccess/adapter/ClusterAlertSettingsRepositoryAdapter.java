package co.istad.notification.dataaccess.adapter;

import co.istad.notification.dataaccess.entity.ClusterAlertSettingsJpaEntity;
import co.istad.notification.dataaccess.repository.ClusterAlertSettingsJpaRepository;
import co.istad.notification.service.dto.ClusterAlertSettings;
import co.istad.notification.service.port.output.ClusterAlertSettingsRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ClusterAlertSettingsRepositoryAdapter implements ClusterAlertSettingsRepositoryPort {

    private final ClusterAlertSettingsJpaRepository jpaRepository;

    @Override
    public Optional<ClusterAlertSettings> findByWorkspaceIdAndClusterId(UUID workspaceId, UUID clusterId) {
        return jpaRepository.findByWorkspaceIdAndClusterId(workspaceId, clusterId).map(this::toDomain);
    }

    @Override
    public Optional<ClusterAlertSettings> findWorkspaceDefault(UUID workspaceId) {
        return jpaRepository.findByWorkspaceIdAndClusterIdIsNull(workspaceId).map(this::toDomain);
    }

    @Override
    public List<ClusterAlertSettings> findAllByWorkspaceId(UUID workspaceId) {
        return jpaRepository.findAllByWorkspaceId(workspaceId).stream().map(this::toDomain).toList();
    }

    @Override
    public ClusterAlertSettings save(ClusterAlertSettings settings) {
        ClusterAlertSettingsJpaEntity entity = toEntity(settings);
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public void deleteByClusterId(UUID clusterId) {
        jpaRepository.deleteByClusterId(clusterId);
    }

    private ClusterAlertSettings toDomain(ClusterAlertSettingsJpaEntity e) {
        List<String> emails = (e.getRecipientEmails() == null || e.getRecipientEmails().isBlank())
                ? List.of()
                : Arrays.stream(e.getRecipientEmails().split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();
        return new ClusterAlertSettings(
                e.getId(),
                e.getWorkspaceId(),
                e.getClusterId(),
                e.isEmailEnabled(),
                emails,
                e.isAlertOnDisconnect(),
                e.isAlertOnNodeUnhealthy(),
                e.isAlertOnPodCrash(),
                e.isAlertOnMetricThreshold(),
                e.isAlertOnLifecycle(),
                e.getCooldownMinutes(),
                e.isSendResolvedEmail(),
                e.getUpdatedAt()
        );
    }

    private ClusterAlertSettingsJpaEntity toEntity(ClusterAlertSettings s) {
        String joined = (s.recipientEmails() == null || s.recipientEmails().isEmpty())
                ? ""
                : String.join(",", s.recipientEmails());
        return ClusterAlertSettingsJpaEntity.builder()
                .id(s.id() != null ? s.id() : UUID.randomUUID())
                .workspaceId(s.workspaceId())
                .clusterId(s.clusterId())
                .emailEnabled(s.emailEnabled())
                .recipientEmails(joined)
                .alertOnDisconnect(s.alertOnDisconnect())
                .alertOnNodeUnhealthy(s.alertOnNodeUnhealthy())
                .alertOnPodCrash(s.alertOnPodCrash())
                .alertOnMetricThreshold(s.alertOnMetricThreshold())
                .alertOnLifecycle(s.alertOnLifecycle())
                .cooldownMinutes(s.cooldownMinutes())
                .sendResolvedEmail(s.sendResolvedEmail())
                .updatedAt(s.updatedAt() != null ? s.updatedAt() : Instant.now())
                .build();
    }
}
