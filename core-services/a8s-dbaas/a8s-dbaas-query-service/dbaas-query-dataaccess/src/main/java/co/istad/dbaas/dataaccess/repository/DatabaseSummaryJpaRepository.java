package co.istad.dbaas.dataaccess.repository;

import co.istad.dbaas.dataaccess.entity.DatabaseSummaryJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DatabaseSummaryJpaRepository extends JpaRepository<DatabaseSummaryJpaEntity, UUID> {
    List<DatabaseSummaryJpaEntity> findAllByWorkspaceId(UUID workspaceId);
}
