package co.istad.cluster.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication(scanBasePackages = {
    "co.istad.cluster",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
@EnableJpaRepositories(basePackages = "co.istad.cluster")
@EntityScan(basePackages = {
    "co.istad.cluster",
    "org.axonframework"
})
public class A8sClusterMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(A8sClusterMainApplication.class, args);
    }
}
