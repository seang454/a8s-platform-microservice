package co.istad.billing.service.port.output;

import co.istad.billing.domain.aggregate.BillingAccountAggregate;

public interface BillingEventPublisherPort {
    void publishBillingAccountCreated(BillingAccountAggregate account);
}
