package co.istad.workspace.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {
    "co.istad.workspace",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
@EnableScheduling
@EnableJpaRepositories(basePackages = "co.istad.workspace.dataaccess.repository")
@EntityScan(basePackages = {
    "co.istad.workspace.dataaccess.entity",
    "org.axonframework"
})
public class WorkspaceCommandMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(WorkspaceCommandMainApplication.class, args);
    }
}
