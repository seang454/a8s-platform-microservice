package co.istad.audit.dataaccess.repository;

import co.istad.audit.dataaccess.document.AuditLogDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AuditLogMongoRepository extends MongoRepository<AuditLogDocument, UUID> {
    List<AuditLogDocument> findAllByUserUuid(UUID userUuid);
    List<AuditLogDocument> findAllByWorkspaceId(UUID workspaceId);
}
