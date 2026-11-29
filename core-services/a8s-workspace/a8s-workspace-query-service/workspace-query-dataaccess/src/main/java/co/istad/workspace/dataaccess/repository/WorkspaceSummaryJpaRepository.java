package co.istad.workspace.dataaccess.repository;

import co.istad.workspace.dataaccess.entity.WorkspaceSummaryJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface WorkspaceSummaryJpaRepository extends JpaRepository<WorkspaceSummaryJpaEntity, UUID> {
    List<WorkspaceSummaryJpaEntity> findAllByUserUuid(UUID userUuid);
}
