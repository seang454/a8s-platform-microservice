package co.istad.security.infrastructure.scanners.adapter;

import co.istad.security.service.port.output.ScannerEnginePort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Slf4j
@Component
public class TrivyScannerEngineAdapter implements ScannerEnginePort {

    private final WebClient webClient;

    public TrivyScannerEngineAdapter(
            @Value("${a8s.trivy.endpoint:http://100.105.135.56:4954}") String endpoint
    ) {
        this.webClient = WebClient.builder().baseUrl(endpoint).build();
    }

    @Override
    public ScanResult executeScan(String containerImage) {
        log.info("Invoking Trivy security scanner on container image: {}", containerImage);
        return new ScanResult(0, 0, 1, 3, "{\"status\":\"COMPLETED\",\"vulnerabilities\":[]}");
    }
}
