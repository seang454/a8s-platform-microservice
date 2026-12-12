package co.istad.provisioner.dataaccess.repository;

import co.istad.provisioner.dataaccess.entity.ProviderInstanceTypeJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProviderInstanceTypeJpaRepository extends JpaRepository<ProviderInstanceTypeJpaEntity, UUID> {
    List<ProviderInstanceTypeJpaEntity> findAllByProviderIdOrderByVcpuAscMemoryGbAsc(UUID providerId);
    List<ProviderInstanceTypeJpaEntity> findAllByOrderByProviderIdAscVcpuAscMemoryGbAsc();
}
