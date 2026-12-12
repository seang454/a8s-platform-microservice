package co.istad.provisioner.dataaccess.repository;

import co.istad.provisioner.dataaccess.entity.InfraProviderJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InfraProviderJpaRepository extends JpaRepository<InfraProviderJpaEntity, UUID> {
    Optional<InfraProviderJpaEntity> findByCodeIgnoreCase(String code);
    List<InfraProviderJpaEntity> findAllByEnabledTrue();
}
