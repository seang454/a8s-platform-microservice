package co.istad.audit.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {
    "co.istad.audit",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
public class AuditMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuditMainApplication.class, args);
    }
}
