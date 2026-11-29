package co.istad.ai.service.port.output;

public interface LlmProviderPort {
    String generateDiagnosis(String prompt);
}
