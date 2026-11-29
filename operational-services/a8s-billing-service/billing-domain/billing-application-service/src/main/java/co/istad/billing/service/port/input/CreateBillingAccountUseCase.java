package co.istad.billing.service.port.input;

import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import java.util.UUID;

public interface CreateBillingAccountUseCase {
    BillingAccountAggregate createBillingAccount(CreateBillingAccountCommand command);

    record CreateBillingAccountCommand(
            UUID workspaceId,
            UUID userUuid
    ) {}
}
