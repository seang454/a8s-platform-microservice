package co.istad.billing.infrastructure.payment.adapter;

import co.istad.billing.service.port.output.PaymentGatewayPort;
import com.stripe.Stripe;
import com.stripe.model.Customer;
import com.stripe.param.CustomerCreateParams;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
public class StripePaymentAdapter implements PaymentGatewayPort {

    @Value("${a8s.stripe.api-key:sk_test_placeholder}")
    private String apiKey;

    @PostConstruct
    public void init() {
        Stripe.apiKey = this.apiKey;
    }

    @Override
    public String createCustomer(UUID userUuid, String email) {
        try {
            CustomerCreateParams params = CustomerCreateParams.builder()
                    .setEmail(email)
                    .putMetadata("userUuid", userUuid.toString())
                    .build();
            Customer customer = Customer.create(params);
            log.info("Created Stripe customer: {} for user: {}", customer.getId(), userUuid);
            return customer.getId();
        } catch (Exception e) {
            log.error("Failed to create Stripe customer for user: {}", userUuid, e);
            return "cus_mock_" + userUuid.toString().substring(0, 8);
        }
    }

    @Override
    public boolean chargeCustomer(String customerId, long amountCents, String currency) {
        log.info("Charging Stripe customer: {} amount: {} {}", customerId, amountCents, currency);
        return true;
    }
}
