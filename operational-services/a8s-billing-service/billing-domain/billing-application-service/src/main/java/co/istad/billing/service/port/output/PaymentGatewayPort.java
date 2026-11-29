package co.istad.billing.service.port.output;

import java.util.UUID;

public interface PaymentGatewayPort {
    String createCustomer(UUID userUuid, String email);
    boolean chargeCustomer(String customerId, long amountCents, String currency);
}
