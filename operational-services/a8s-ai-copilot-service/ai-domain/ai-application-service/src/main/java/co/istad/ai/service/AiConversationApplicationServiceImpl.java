package co.istad.ai.service;

import co.istad.ai.domain.aggregate.AiConversationAggregate;
import co.istad.ai.domain.command.StartAiConversationCommand;
import co.istad.ai.service.port.input.GetAiConversationUseCase;
import co.istad.ai.service.port.input.StartAiConversationUseCase;
import co.istad.ai.service.port.output.AiConversationRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiConversationApplicationServiceImpl implements StartAiConversationUseCase, GetAiConversationUseCase {

    private final AiConversationRepositoryPort repositoryPort;
    private final CommandGateway commandGateway;

    @Override
    public AiConversationAggregate startConversation(StartConversationCommand command) {
        UUID conversationId = UUID.randomUUID();
        String title = command.title() != null ? command.title() : "New Diagnosis Session";
        StartAiConversationCommand axonCommand = new StartAiConversationCommand(
                conversationId,
                command.userUuid(),
                command.workspaceId(),
                title,
                "gemini-2.5-flash"
        );
        log.info("Dispatching StartAiConversationCommand via Axon CommandGateway for conversationId={}", conversationId);
        commandGateway.sendAndWait(axonCommand);

        return repositoryPort.findById(conversationId).orElseGet(() -> AiConversationAggregate.builder()
                .id(conversationId)
                .userUuid(command.userUuid())
                .workspaceId(command.workspaceId())
                .title(title)
                .modelName("gemini-2.5-flash")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build());
    }

    @Override
    public Optional<AiConversationAggregate> getConversationById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    public List<AiConversationAggregate> getConversationsByUserUuid(UUID userUuid) {
        return repositoryPort.findAllByUserUuid(userUuid);
    }

    @Override
    public List<AiConversationAggregate> getConversationsByWorkspaceId(UUID workspaceId) {
        return repositoryPort.findAllByWorkspaceId(workspaceId);
    }
}
