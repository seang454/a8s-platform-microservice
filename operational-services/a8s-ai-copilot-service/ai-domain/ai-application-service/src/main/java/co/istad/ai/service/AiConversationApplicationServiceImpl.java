package co.istad.ai.service;

import co.istad.ai.domain.aggregate.AiConversationAggregate;
import co.istad.ai.service.port.input.GetAiConversationUseCase;
import co.istad.ai.service.port.input.StartAiConversationUseCase;
import co.istad.ai.service.port.output.AiConversationRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AiConversationApplicationServiceImpl implements StartAiConversationUseCase, GetAiConversationUseCase {

    private final AiConversationRepositoryPort repositoryPort;

    @Override
    public AiConversationAggregate startConversation(StartConversationCommand command) {
        AiConversationAggregate c = AiConversationAggregate.startNew(
                command.userUuid(),
                command.workspaceId(),
                command.title()
        );
        return repositoryPort.save(c);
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
