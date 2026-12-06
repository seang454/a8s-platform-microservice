package co.istad.workspace.dataaccess.repository;

import co.istad.workspace.dataaccess.entity.WorkspaceInvitationJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkspaceInvitationJpaRepository extends JpaRepository<WorkspaceInvitationJpaEntity, UUID> {
    List<WorkspaceInvitationJpaEntity> findAllByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);
    List<WorkspaceInvitationJpaEntity> findAllByInvitedEmailIgnoreCaseOrderByCreatedAtDesc(String invitedEmail);
    Optional<WorkspaceInvitationJpaEntity> findByToken(String token);
}
