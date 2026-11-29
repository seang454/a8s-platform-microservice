package co.istad.dbaas.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
    "co.istad.dbaas",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
@EnableJpaRepositories(basePackages = "co.istad.dbaas")
@EntityScan(basePackages = {
    "co.istad.dbaas",
    "org.axonframework"
})
public class DbaasCommandMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(DbaasCommandMainApplication.class, args);
    }
}
