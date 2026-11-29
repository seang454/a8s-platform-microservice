package co.istad.billing.dataaccess.repository;

import co.istad.billing.dataaccess.entity.BillingAccountJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface BillingAccountJpaRepository extends JpaRepository<BillingAccountJpaEntity, UUID> {
    Optional<BillingAccountJpaEntity> findByWorkspaceId(UUID workspaceId);
    Optional<BillingAccountJpaEntity> findByUserUuid(UUID userUuid);
}
