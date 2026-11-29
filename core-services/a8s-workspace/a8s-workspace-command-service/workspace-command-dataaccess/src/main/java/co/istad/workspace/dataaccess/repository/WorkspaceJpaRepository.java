package co.istad.workspace.dataaccess.repository;

import co.istad.workspace.dataaccess.entity.WorkspaceJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkspaceJpaRepository extends JpaRepository<WorkspaceJpaEntity, UUID> {
    Optional<WorkspaceJpaEntity> findByName(String name);
    List<WorkspaceJpaEntity> findAllByUserUuid(UUID userUuid);
}
