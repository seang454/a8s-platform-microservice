package co.istad.a8scommonaxon.processor;

import org.axonframework.config.EventProcessingConfiguration;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.messaging.deadletter.SequencedDeadLetterProcessor;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * =========================================================================================
 * DEAD LETTER PROCESSOR SERVICE (MANUAL / SCHEDULED RETRY TRIGGER)
 * =========================================================================================
 *
 * When an event fails in an @EventHandler, Axon stores it in the 'dead_letter_entry' table.
 * Axon will NEVER automatically retry it in the live stream to prevent blocking other events.
 *
 * This service provides the mechanism to manually or periodically retry (reprocess)
 * those quarantined dead letters so they can be saved into read projections.
 */
@Component
public class DeadLetterProcessor {

    private final EventProcessingConfiguration processingConfig;
    private final ExecutorService executorService;

    public DeadLetterProcessor(EventProcessingConfiguration processingConfig) {
        this.processingConfig = processingConfig;
        this.executorService = Executors.newFixedThreadPool(5);
    }

    public CompletableFuture<Boolean> processorAnyFor(String processingGroup) {
        SequencedDeadLetterProcessor<EventMessage<?>> letterProcessor =
                processingConfig.sequencedDeadLetterProcessor(processingGroup)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "There is no Dead-Letter Queue configured for processing group ["
                                        + processingGroup + "]"
                        ));
        return CompletableFuture.supplyAsync(letterProcessor::processAny, executorService);
    }
}
