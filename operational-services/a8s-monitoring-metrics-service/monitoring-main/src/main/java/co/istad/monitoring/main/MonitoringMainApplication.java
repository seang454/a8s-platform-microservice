package co.istad.monitoring.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {
    "co.istad.monitoring",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
public class MonitoringMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(MonitoringMainApplication.class, args);
    }
}
