package co.istad.ai.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.ai.dataaccess.document.AiConversationDocument;
import co.istad.ai.dataaccess.mapper.AiConversationDataAccessMapper;
import co.istad.ai.dataaccess.repository.AiConversationMongoRepository;
import co.istad.ai.domain.aggregate.AiConversationAggregate;
import co.istad.ai.service.port.output.AiConversationRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class AiConversationRepositoryAdapter implements AiConversationRepositoryPort {

    private final AiConversationMongoRepository repository;
    private final AiConversationDataAccessMapper mapper;

    

    @Override
    public AiConversationAggregate save(AiConversationAggregate aggregate) {
        AiConversationDocument doc = mapper.toDocument(aggregate);
        AiConversationDocument saved = repository.save(doc);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<AiConversationAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<AiConversationAggregate> findAllByUserUuid(UUID userUuid) {
        return repository.findAllByUserUuid(userUuid)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<AiConversationAggregate> findAllByWorkspaceId(UUID workspaceId) {
        return repository.findAllByWorkspaceId(workspaceId)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
