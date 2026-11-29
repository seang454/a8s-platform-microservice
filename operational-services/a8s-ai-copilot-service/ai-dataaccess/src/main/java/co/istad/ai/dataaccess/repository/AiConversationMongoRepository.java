package co.istad.ai.dataaccess.repository;

import co.istad.ai.dataaccess.document.AiConversationDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AiConversationMongoRepository extends MongoRepository<AiConversationDocument, UUID> {
    List<AiConversationDocument> findAllByUserUuid(UUID userUuid);
    List<AiConversationDocument> findAllByWorkspaceId(UUID workspaceId);
}
