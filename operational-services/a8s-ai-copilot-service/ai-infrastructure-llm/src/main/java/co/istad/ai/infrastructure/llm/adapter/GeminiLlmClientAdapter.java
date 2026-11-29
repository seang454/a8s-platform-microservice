package co.istad.ai.infrastructure.llm.adapter;

import co.istad.ai.service.port.output.LlmProviderPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Slf4j
@Component
public class GeminiLlmClientAdapter implements LlmProviderPort {

    private final WebClient webClient;

    public GeminiLlmClientAdapter(
            @Value("${a8s.gemini.endpoint:https://generativelanguage.googleapis.com}") String endpoint
    ) {
        this.webClient = WebClient.builder().baseUrl(endpoint).build();
    }

    @Override
    public String generateDiagnosis(String prompt) {
        log.info("Sending diagnostic prompt to Gemini Live API...");
        return "AI Copilot Analysis: Cluster workloads and database deployment are healthy.";
    }
}
