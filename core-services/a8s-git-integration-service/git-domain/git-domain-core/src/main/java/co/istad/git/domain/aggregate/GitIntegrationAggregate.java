package co.istad.git.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.git.domain.command.LinkGitRepositoryCommand;
import co.istad.git.domain.command.SyncGitRepositoryCommand;
import co.istad.git.domain.enums.GitProvider;
import co.istad.git.domain.event.GitRepositoryLinkedEvent;
import co.istad.git.domain.event.GitRepositorySyncedEvent;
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
public class GitIntegrationAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID workspaceId;
    private UUID userUuid;
    private GitProvider provider;
    private String repositoryUrl;
    private String defaultBranch;
    private String webhookSecret;
    private String accessTokenEncrypted;
    private Instant createdAt;
    private Instant lastSyncedAt;

    @CommandHandler
    public GitIntegrationAggregate(LinkGitRepositoryCommand command) {
        log.info("Handling LinkGitRepositoryCommand for integration ID: {}", command.integrationId());
        Objects.requireNonNull(command.workspaceId(), "Workspace ID required");
        Objects.requireNonNull(command.userUuid(), "User UUID required");
        Objects.requireNonNull(command.repositoryUrl(), "Repository URL required");

        UUID iId = command.integrationId() != null ? command.integrationId() : UUID.randomUUID();

        GitRepositoryLinkedEvent event = GitRepositoryLinkedEvent.builder()
                .integrationId(iId)
                .workspaceId(command.workspaceId())
                .userUuid(command.userUuid())
                .provider(command.provider() != null ? command.provider() : GitProvider.GITHUB)
                .repositoryUrl(command.repositoryUrl())
                .defaultBranch(command.defaultBranch() != null ? command.defaultBranch() : "main")
                .linkedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(SyncGitRepositoryCommand command) {
        log.info("Handling SyncGitRepositoryCommand for integration ID: {}", command.integrationId());

        GitRepositorySyncedEvent event = GitRepositorySyncedEvent.builder()
                .integrationId(this.id)
                .syncedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(GitRepositoryLinkedEvent event) {
        this.id = event.integrationId();
        this.workspaceId = event.workspaceId();
        this.userUuid = event.userUuid();
        this.provider = event.provider();
        this.repositoryUrl = event.repositoryUrl();
        this.defaultBranch = event.defaultBranch();
        this.createdAt = event.linkedAt();
        this.lastSyncedAt = event.linkedAt();
    }

    @EventSourcingHandler
    public void on(GitRepositorySyncedEvent event) {
        this.lastSyncedAt = event.syncedAt();
    }

    public static GitIntegrationAggregate linkRepository(
            UUID workspaceId, UUID userUuid, GitProvider provider, String repoUrl, String defaultBranch
    ) {
        GitIntegrationAggregate git = new GitIntegrationAggregate();
        git.setId(UUID.randomUUID());
        git.setWorkspaceId(Objects.requireNonNull(workspaceId, "Workspace ID required"));
        git.setUserUuid(Objects.requireNonNull(userUuid, "User UUID required"));
        git.setProvider(provider != null ? provider : GitProvider.GITHUB);
        git.setRepositoryUrl(Objects.requireNonNull(repoUrl, "Repo URL required"));
        git.setDefaultBranch(defaultBranch != null ? defaultBranch : "main");
        git.setCreatedAt(Instant.now());
        git.setLastSyncedAt(Instant.now());
        return git;
    }
}
