package co.istad.terminal.main;

import org.axonframework.eventsourcing.eventstore.EventStorageEngine;
import org.axonframework.eventsourcing.eventstore.inmemory.InMemoryEventStorageEngine;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication(scanBasePackages = {
    "co.istad.terminal",
    "co.istad.a8scommonsecurity",
    "co.istad.a8scommoncore"
})
public class TerminalMainApplication {

    public static void main(String[] args) {
        SpringApplication.run(TerminalMainApplication.class, args);
    }

    @Bean
    public EventStorageEngine eventStorageEngine() {
        return new InMemoryEventStorageEngine();
    }
}
