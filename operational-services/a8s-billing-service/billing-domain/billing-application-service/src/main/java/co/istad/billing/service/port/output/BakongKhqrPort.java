package co.istad.billing.service.port.output;

import java.math.BigDecimal;

public interface BakongKhqrPort {

    KhqrGenerationResult generateKhqr(BigDecimal amount, String currency, String billNumber, String description);

    KhqrPaymentStatus checkPaymentStatus(String md5);

    record KhqrGenerationResult(String qrString, String md5, BigDecimal amount, String currency) {}

    record KhqrPaymentStatus(String md5, String status, String transactionHash) {}
}
