package co.istad.workspace.dataaccess.repository;

import co.istad.workspace.dataaccess.entity.WorkspaceMemberJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkspaceMemberJpaRepository extends JpaRepository<WorkspaceMemberJpaEntity, UUID> {
    List<WorkspaceMemberJpaEntity> findAllByWorkspaceId(UUID workspaceId);
    List<WorkspaceMemberJpaEntity> findAllByUserUuid(UUID userUuid);
    Optional<WorkspaceMemberJpaEntity> findByWorkspaceIdAndUserUuid(UUID workspaceId, UUID userUuid);
    void deleteByWorkspaceIdAndUserUuid(UUID workspaceId, UUID userUuid);
}
