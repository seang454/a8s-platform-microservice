package co.istad.backup.dataaccess.repository;

import co.istad.backup.dataaccess.entity.DatabaseBackupJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DatabaseBackupJpaRepository extends JpaRepository<DatabaseBackupJpaEntity, UUID> {
    List<DatabaseBackupJpaEntity> findAllByDatabaseId(UUID databaseId);
    List<DatabaseBackupJpaEntity> findAllByWorkspaceId(UUID workspaceId);
}
