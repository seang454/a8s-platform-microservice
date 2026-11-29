package co.istad.terminal.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {
    "co.istad.terminal",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
public class TerminalMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(TerminalMainApplication.class, args);
    }
}
