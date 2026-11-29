package co.istad.billing.service.port.input;

import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import java.util.Optional;
import java.util.UUID;

public interface GetBillingAccountUseCase {
    Optional<BillingAccountAggregate> getBillingAccountById(UUID id);
    Optional<BillingAccountAggregate> getBillingAccountByWorkspaceId(UUID workspaceId);
    Optional<BillingAccountAggregate> getBillingAccountByUserUuid(UUID userUuid);
}
