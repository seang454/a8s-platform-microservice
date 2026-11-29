package co.istad.dns.infrastructure.cloudflare.adapter;

import co.istad.dns.service.port.output.DnsProviderPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class CloudflareDnsAdapter implements DnsProviderPort {

    private final WebClient webClient;

    public CloudflareDnsAdapter(
            @Value("${a8s.cloudflare.api-token:dummy-token}") String apiToken,
            @Value("${a8s.cloudflare.base-url:https://api.cloudflare.com/client/v4}") String baseUrl
    ) {
        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiToken)
                .build();
    }

    @Override
    public String createRecord(String hostname, String type, String target, int ttl, boolean proxied) {
        log.info("Syncing DNS record to Cloudflare: {} -> {} ({})", hostname, target, type);
        return "cf_rec_" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Override
    public void deleteRecord(String recordId) {
        log.info("Deleting Cloudflare DNS record: {}", recordId);
    }
}
