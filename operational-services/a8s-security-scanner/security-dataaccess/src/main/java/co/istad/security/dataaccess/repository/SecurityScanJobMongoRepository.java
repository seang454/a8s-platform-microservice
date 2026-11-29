package co.istad.security.dataaccess.repository;

import co.istad.security.dataaccess.document.SecurityScanJobDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SecurityScanJobMongoRepository extends MongoRepository<SecurityScanJobDocument, UUID> {
    List<SecurityScanJobDocument> findAllByProjectId(UUID projectId);
}
