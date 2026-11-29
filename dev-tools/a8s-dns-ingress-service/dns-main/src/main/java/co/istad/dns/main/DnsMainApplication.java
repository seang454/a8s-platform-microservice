package co.istad.dns.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
    "co.istad.dns",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
@EnableJpaRepositories(basePackages = "co.istad.dns")
@EntityScan(basePackages = {
    "co.istad.dns",
    "org.axonframework"
})
public class DnsMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(DnsMainApplication.class, args);
    }
}
