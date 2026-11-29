package co.istad.a8scommonaxon.config;

import co.istad.a8scommonaxon.processor.DeadLetterProcessor;
import co.istad.a8scommonaxon.rest.DlqController;
import org.axonframework.common.jpa.EntityManagerProvider;
import org.axonframework.config.EventProcessingConfiguration;
import org.axonframework.eventhandling.tokenstore.TokenStore;
import org.axonframework.eventhandling.tokenstore.jpa.JpaTokenStore;
import org.axonframework.eventsourcing.EventCountSnapshotTriggerDefinition;
import org.axonframework.eventsourcing.SnapshotTriggerDefinition;
import org.axonframework.eventsourcing.Snapshotter;
import org.axonframework.serialization.Serializer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Enterprise Axon Framework common configuration:
 * 1. JpaTokenStore for tracking event processors
 * 2. EventCountSnapshotTriggerDefinition for Aggregate snapshotting
 * 3. DeadLetterProcessor & DlqController for manual/scheduled DLQ reprocessing
 */
@Configuration
@ConditionalOnClass(JpaTokenStore.class)
public class AxonCommonConfig {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(EntityManagerProvider.class)
    public TokenStore tokenStore(EntityManagerProvider entityManagerProvider, Serializer serializer) {
        return JpaTokenStore.builder()
                .serializer(serializer)
                .entityManagerProvider(entityManagerProvider)
                .build();
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(Snapshotter.class)
    public SnapshotTriggerDefinition snapshotTriggerDefinition(Snapshotter snapshotter) {
        return new EventCountSnapshotTriggerDefinition(snapshotter, 5);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(EventProcessingConfiguration.class)
    public DeadLetterProcessor deadLetterProcessor(EventProcessingConfiguration processingConfig) {
        return new DeadLetterProcessor(processingConfig);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(DeadLetterProcessor.class)
    public DlqController dlqController(DeadLetterProcessor deadLetterProcessor) {
        return new DlqController(deadLetterProcessor);
    }
}
