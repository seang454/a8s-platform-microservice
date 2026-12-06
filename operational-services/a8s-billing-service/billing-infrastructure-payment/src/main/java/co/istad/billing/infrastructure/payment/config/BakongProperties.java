package co.istad.billing.infrastructure.payment.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "bakong")
public class BakongProperties {
    private String accountId = "sim_pengseang@aclb";
    private String gatewayUrl = "https://bakong-relay.seang.shop";
    private String gatewaySecret = "";
    private String relayKey = "";
    private boolean nbcApiMode = true;
    private int paymentPendingWindowMinutes = 1440;
    private boolean testMode = false;
    private double testPrice = 0.01;
    private boolean mockMode = false;
}
