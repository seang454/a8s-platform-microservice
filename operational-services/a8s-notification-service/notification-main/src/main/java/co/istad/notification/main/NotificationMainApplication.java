package co.istad.notification.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
    "co.istad.notification",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
@EnableJpaRepositories(basePackages = "co.istad.notification")
@EntityScan(basePackages = {
    "co.istad.notification",
    "org.axonframework"
})
public class NotificationMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationMainApplication.class, args);
    }
}
