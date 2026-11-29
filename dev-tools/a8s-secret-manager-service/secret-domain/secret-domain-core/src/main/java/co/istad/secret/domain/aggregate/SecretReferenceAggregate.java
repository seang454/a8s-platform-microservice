package co.istad.secret.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.secret.domain.command.CreateSecretReferenceCommand;
import co.istad.secret.domain.command.UpdateSecretVersionCommand;
import co.istad.secret.domain.event.SecretReferenceCreatedEvent;
import co.istad.secret.domain.event.SecretVersionUpdatedEvent;
import lombok.*;
import lombok.experimental.SuperBuilder;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Aggregate
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Slf4j
public class SecretReferenceAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID workspaceId;
    private String secretKey;
    private String vaultPath;
    private int version;
    private String description;
    private Instant createdAt;
    private Instant updatedAt;

    @CommandHandler
    public SecretReferenceAggregate(CreateSecretReferenceCommand command) {
        log.info("Handling CreateSecretReferenceCommand for secret ID: {}", command.secretId());
        Objects.requireNonNull(command.workspaceId(), "Workspace ID required");
        Objects.requireNonNull(command.secretKey(), "Secret key required");
        Objects.requireNonNull(command.vaultPath(), "Vault path required");

        UUID sId = command.secretId() != null ? command.secretId() : UUID.randomUUID();

        SecretReferenceCreatedEvent event = SecretReferenceCreatedEvent.builder()
                .secretId(sId)
                .workspaceId(command.workspaceId())
                .secretKey(command.secretKey())
                .vaultPath(command.vaultPath())
                .version(1)
                .description(command.description())
                .createdAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(UpdateSecretVersionCommand command) {
        log.info("Handling UpdateSecretVersionCommand for secret ID: {}", command.secretId());

        SecretVersionUpdatedEvent event = SecretVersionUpdatedEvent.builder()
                .secretId(this.id)
                .newVersion(command.newVersion())
                .updatedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(SecretReferenceCreatedEvent event) {
        this.id = event.secretId();
        this.workspaceId = event.workspaceId();
        this.secretKey = event.secretKey();
        this.vaultPath = event.vaultPath();
        this.version = event.version();
        this.description = event.description();
        this.createdAt = event.createdAt();
        this.updatedAt = event.createdAt();
    }

    @EventSourcingHandler
    public void on(SecretVersionUpdatedEvent event) {
        this.version = event.newVersion();
        this.updatedAt = event.updatedAt();
    }

    public static SecretReferenceAggregate createReference(UUID workspaceId, String key, String vaultPath, String desc) {
        SecretReferenceAggregate s = new SecretReferenceAggregate();
        s.setId(UUID.randomUUID());
        s.setWorkspaceId(Objects.requireNonNull(workspaceId, "Workspace ID required"));
        s.setSecretKey(Objects.requireNonNull(key, "Secret key required"));
        s.setVaultPath(Objects.requireNonNull(vaultPath, "Vault path required"));
        s.setVersion(1);
        s.setDescription(desc);
        s.setCreatedAt(Instant.now());
        s.setUpdatedAt(Instant.now());
        return s;
    }
}
