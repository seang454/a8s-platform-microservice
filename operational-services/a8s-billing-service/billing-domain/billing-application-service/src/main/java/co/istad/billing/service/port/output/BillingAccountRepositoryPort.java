package co.istad.billing.service.port.output;

import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import java.util.Optional;
import java.util.UUID;

public interface BillingAccountRepositoryPort {
    BillingAccountAggregate save(BillingAccountAggregate aggregate);
    Optional<BillingAccountAggregate> findById(UUID id);
    Optional<BillingAccountAggregate> findByWorkspaceId(UUID workspaceId);
    Optional<BillingAccountAggregate> findByUserUuid(UUID userUuid);
    void deleteById(UUID id);
}
