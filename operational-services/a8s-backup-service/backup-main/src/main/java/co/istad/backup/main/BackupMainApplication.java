package co.istad.backup.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
    "co.istad.backup",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
@EnableJpaRepositories(basePackages = "co.istad.backup")
@EntityScan(basePackages = {
    "co.istad.backup",
    "org.axonframework"
})
public class BackupMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackupMainApplication.class, args);
    }
}
