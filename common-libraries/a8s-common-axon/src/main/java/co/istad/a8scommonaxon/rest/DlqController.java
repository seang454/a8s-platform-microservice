package co.istad.a8scommonaxon.rest;

import co.istad.a8scommonaxon.processor.DeadLetterProcessor;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/v1/dlq")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
@ConditionalOnBean(DeadLetterProcessor.class)
public class DlqController {

    private final DeadLetterProcessor deadLetterProcessor;

    @PostMapping("/{processing-group}/retry")
    public CompletableFuture<Boolean> processAny(@PathVariable("processing-group") String processingGroup) {
        return deadLetterProcessor.processorAnyFor(processingGroup);
    }
}
