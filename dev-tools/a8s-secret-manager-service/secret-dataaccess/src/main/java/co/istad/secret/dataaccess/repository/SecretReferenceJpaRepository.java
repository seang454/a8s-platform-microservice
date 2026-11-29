package co.istad.secret.dataaccess.repository;

import co.istad.secret.dataaccess.entity.SecretReferenceJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SecretReferenceJpaRepository extends JpaRepository<SecretReferenceJpaEntity, UUID> {
    Optional<SecretReferenceJpaEntity> findByWorkspaceIdAndSecretKey(UUID workspaceId, String secretKey);
    List<SecretReferenceJpaEntity> findAllByWorkspaceId(UUID workspaceId);
}
