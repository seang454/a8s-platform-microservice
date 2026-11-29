package co.istad.orchestrator.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
    "co.istad.orchestrator",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
@EnableJpaRepositories(basePackages = "co.istad.orchestrator")
@EntityScan(basePackages = {
    "co.istad.orchestrator",
    "org.axonframework"
})
public class OrchestratorMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrchestratorMainApplication.class, args);
    }
}
