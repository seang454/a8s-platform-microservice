package co.istad.git.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
    "co.istad.git",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
@EnableJpaRepositories(basePackages = "co.istad.git.dataaccess.repository")
@EntityScan(basePackages = {
    "co.istad.git.dataaccess.entity",
    "org.axonframework"
})
public class GitMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(GitMainApplication.class, args);
    }
}
