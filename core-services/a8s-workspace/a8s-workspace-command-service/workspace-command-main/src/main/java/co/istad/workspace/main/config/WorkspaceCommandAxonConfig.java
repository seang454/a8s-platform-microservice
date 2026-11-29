package co.istad.workspace.main.config;

import co.istad.a8scommonaxon.policy.RetryConstrainedEnqueuePolicy;
import org.axonframework.common.jpa.EntityManagerProvider;
import org.axonframework.common.transaction.TransactionManager;
import org.axonframework.config.ConfigurerModule;
import org.axonframework.eventhandling.deadletter.jpa.JpaSequencedDeadLetterQueue;
import org.axonframework.eventsourcing.EventCountSnapshotTriggerDefinition;
import org.axonframework.eventsourcing.SnapshotTriggerDefinition;
import org.axonframework.eventsourcing.Snapshotter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

/**
 * Axon Command-Side Configuration for Workspace Command Service:
 * 1. SnapshotTriggerDefinition (takes snapshot every 5 events)
 * 2. JpaSequencedDeadLetterQueue (quarantines failed events in dead_letter_entry)
 * 3. RetryConstrainedEnqueuePolicy (retries up to 5 times before eviction)
 */
@Configuration
public class WorkspaceCommandAxonConfig {

    public static final String PROCESSING_GROUP = "workspace-group";

    @Bean
    public SnapshotTriggerDefinition workspaceSnapshotTriggerDefinition(@Lazy Snapshotter snapshotter) {
        return new EventCountSnapshotTriggerDefinition(snapshotter, 5);
    }

    @Bean
    public ConfigurerModule deadLetterQueueConfigurerModule() {
        return configurer -> configurer.eventProcessing().registerDeadLetterQueue(
                PROCESSING_GROUP,
                config -> JpaSequencedDeadLetterQueue.builder()
                        .processingGroup(PROCESSING_GROUP)
                        .entityManagerProvider(config.getComponent(EntityManagerProvider.class))
                        .transactionManager(config.getComponent(TransactionManager.class))
                        .serializer(config.eventSerializer())
                        .build()
        );
    }

    @Bean
    public ConfigurerModule enqueuePolicyConfigurerModule() {
        return configurer -> configurer.eventProcessing().registerDeadLetterPolicy(
                PROCESSING_GROUP,
                config -> new RetryConstrainedEnqueuePolicy(5)
        );
    }
}
