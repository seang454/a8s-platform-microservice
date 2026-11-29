package co.istad.billing.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
    "co.istad.billing",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
@EnableJpaRepositories(basePackages = "co.istad.billing")
@EntityScan(basePackages = {
    "co.istad.billing",
    "org.axonframework"
})
public class BillingMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillingMainApplication.class, args);
    }
}
