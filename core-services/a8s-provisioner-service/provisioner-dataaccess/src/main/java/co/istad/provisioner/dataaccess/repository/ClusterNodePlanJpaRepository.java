package co.istad.provisioner.dataaccess.repository;

import co.istad.provisioner.dataaccess.entity.ClusterNodePlanJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClusterNodePlanJpaRepository extends JpaRepository<ClusterNodePlanJpaEntity, UUID> {
    Optional<ClusterNodePlanJpaEntity> findByPlanCodeIgnoreCase(String planCode);
    List<ClusterNodePlanJpaEntity> findAllByEnabledTrue();
    List<ClusterNodePlanJpaEntity> findAllByProviderId(UUID providerId);
    List<ClusterNodePlanJpaEntity> findAllByProviderIdAndEnabledTrue(UUID providerId);
}
