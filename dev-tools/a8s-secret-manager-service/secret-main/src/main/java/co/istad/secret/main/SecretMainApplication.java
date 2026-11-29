package co.istad.secret.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
    "co.istad.secret",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
@EnableJpaRepositories(basePackages = "co.istad.secret")
@EntityScan(basePackages = {
    "co.istad.secret",
    "org.axonframework"
})
public class SecretMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(SecretMainApplication.class, args);
    }
}
