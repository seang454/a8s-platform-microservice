package co.istad.provisioner.dataaccess.repository;

import co.istad.provisioner.dataaccess.entity.InfraRegionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InfraRegionJpaRepository extends JpaRepository<InfraRegionJpaEntity, UUID> {
    Optional<InfraRegionJpaEntity> findByProviderIdAndCodeIgnoreCase(UUID providerId, String code);
    List<InfraRegionJpaEntity> findAllByProviderId(UUID providerId);
    List<InfraRegionJpaEntity> findAllByProviderIdAndEnabledTrue(UUID providerId);
}
