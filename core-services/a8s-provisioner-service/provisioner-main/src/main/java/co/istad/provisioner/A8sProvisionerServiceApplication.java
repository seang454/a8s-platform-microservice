package co.istad.provisioner;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"co.istad.provisioner", "co.istad.a8scommonsecurity"})
@EnableScheduling
public class A8sProvisionerServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(A8sProvisionerServiceApplication.class, args);
	}

}
