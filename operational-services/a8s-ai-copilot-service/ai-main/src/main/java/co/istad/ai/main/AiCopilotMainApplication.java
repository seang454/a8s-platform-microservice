package co.istad.ai.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {
    "co.istad.ai",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
public class AiCopilotMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiCopilotMainApplication.class, args);
    }
}
