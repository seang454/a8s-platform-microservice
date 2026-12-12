package co.istad.provisioner.dataaccess.repository;

import co.istad.provisioner.dataaccess.entity.ProvisioningJobJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProvisioningJobJpaRepository extends JpaRepository<ProvisioningJobJpaEntity, UUID> {
    List<ProvisioningJobJpaEntity> findAllByProvisionedClusterIdOrderByStartedAtDesc(UUID provisionedClusterId);
    void deleteAllByProvisionedClusterId(UUID provisionedClusterId);
}
