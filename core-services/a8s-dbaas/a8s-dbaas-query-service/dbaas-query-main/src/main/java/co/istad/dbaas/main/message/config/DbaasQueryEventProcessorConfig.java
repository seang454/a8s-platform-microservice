package co.istad.dbaas.main.message.config;

import lombok.extern.slf4j.Slf4j;
import org.axonframework.config.EventProcessingConfigurer;
import org.axonframework.extensions.kafka.eventhandling.consumer.subscribable.SubscribableKafkaMessageSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

/**
 * =========================================================================================
 * AXON EVENT PROCESSOR BINDING CONFIGURATION
 * =========================================================================================
 *
 * Purpose:
 * Connects the Kafka Message Source to the Axon Event Processor group ("dbaas-group")
 * where DatabaseAxonKafkaListener lives.
 */
@Configuration
@Slf4j
public class DbaasQueryEventProcessorConfig {

    @Autowired
    public void configureKafkaEventProcessor(
            EventProcessingConfigurer eventProcessingConfigurer,
            SubscribableKafkaMessageSource<String, byte[]> dbaasQueryKafkaMessageSource
    ) {
        log.info("Configuring Subscribing Kafka Event Processor for processing group: {}", AxonKafkaConfig.PROCESSOR_NAME);
        eventProcessingConfigurer.registerSubscribingEventProcessor(
                AxonKafkaConfig.PROCESSOR_NAME,
                configuration -> dbaasQueryKafkaMessageSource
        );
    }
}
