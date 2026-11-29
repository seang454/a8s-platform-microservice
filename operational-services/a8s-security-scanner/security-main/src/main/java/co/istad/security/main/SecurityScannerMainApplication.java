package co.istad.security.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {
    "co.istad.security",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
public class SecurityScannerMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(SecurityScannerMainApplication.class, args);
    }
}
