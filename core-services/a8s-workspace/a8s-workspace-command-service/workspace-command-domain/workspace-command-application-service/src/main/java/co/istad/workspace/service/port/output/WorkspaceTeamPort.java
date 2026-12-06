package co.istad.workspace.service.port.output;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkspaceTeamPort {

    record WorkspaceMemberRecord(
            UUID id,
            UUID workspaceId,
            UUID userUuid,
            String username,
            String email,
            String role,
            Instant joinedAt
    ) {}

    record WorkspaceInvitationRecord(
            UUID id,
            UUID workspaceId,
            String invitedEmail,
            String role,
            String token,
            String status,
            UUID invitedByUuid,
            Instant createdAt,
            Instant expiresAt
    ) {}

    List<WorkspaceMemberRecord> findMembersByWorkspaceId(UUID workspaceId);

    List<WorkspaceMemberRecord> findMembershipsByUserUuid(UUID userUuid);

    Optional<WorkspaceMemberRecord> findMember(UUID workspaceId, UUID userUuid);

    WorkspaceMemberRecord saveMember(WorkspaceMemberRecord member);

    void deleteMember(UUID workspaceId, UUID userUuid);

    List<WorkspaceInvitationRecord> findInvitationsByWorkspaceId(UUID workspaceId);

    List<WorkspaceInvitationRecord> findInvitationsByEmail(String email);

    Optional<WorkspaceInvitationRecord> findInvitationByToken(String token);

    Optional<WorkspaceInvitationRecord> findInvitationById(UUID id);

    WorkspaceInvitationRecord saveInvitation(WorkspaceInvitationRecord invitation);

    void deleteInvitation(UUID id);
}
