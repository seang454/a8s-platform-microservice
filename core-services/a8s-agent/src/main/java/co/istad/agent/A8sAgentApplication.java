package co.istad.agent;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.concurrent.CountDownLatch;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class A8sAgentApplication {

    private final CountDownLatch keepAliveLatch = new CountDownLatch(1);

    public static void main(String[] args) {
        SpringApplication.run(A8sAgentApplication.class, args);
    }

    @PostConstruct
    void startKeepAlive() {
        Thread thread = new Thread(() -> {
            try {
                keepAliveLatch.await();
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }, "a8s-agent-keepalive");
        thread.setDaemon(false);
        thread.start();
    }

    @PreDestroy
    void stopKeepAlive() {
        keepAliveLatch.countDown();
    }
}
