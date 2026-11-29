package co.istad.billing.message.publisher;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import co.istad.billing.service.port.output.BillingEventPublisherPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingEventKafkaPublisher implements BillingEventPublisherPort {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public void publishBillingAccountCreated(BillingAccountAggregate account) {
        A8sEvent<BillingAccountAggregate> event = new A8sEvent<>("BILLING_ACCOUNT_CREATED", account.getId(), account);
        log.info("Publishing BILLING_ACCOUNT_CREATED event for account ID: {}", account.getId());
        kafkaTemplate.send(A8sKafkaTopics.BILLING_EVENTS, account.getId().toString(), event);
    }
}
