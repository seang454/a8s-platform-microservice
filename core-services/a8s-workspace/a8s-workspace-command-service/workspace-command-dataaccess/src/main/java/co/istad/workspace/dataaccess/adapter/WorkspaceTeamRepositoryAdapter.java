package co.istad.workspace.dataaccess.adapter;

import co.istad.workspace.dataaccess.entity.WorkspaceInvitationJpaEntity;
import co.istad.workspace.dataaccess.entity.WorkspaceMemberJpaEntity;
import co.istad.workspace.dataaccess.repository.WorkspaceInvitationJpaRepository;
import co.istad.workspace.dataaccess.repository.WorkspaceMemberJpaRepository;
import co.istad.workspace.service.port.output.WorkspaceTeamPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WorkspaceTeamRepositoryAdapter implements WorkspaceTeamPort {

    private final WorkspaceMemberJpaRepository memberRepository;
    private final WorkspaceInvitationJpaRepository invitationRepository;

    @Override
    public List<WorkspaceMemberRecord> findMembersByWorkspaceId(UUID workspaceId) {
        return memberRepository.findAllByWorkspaceId(workspaceId).stream()
                .map(this::toMemberRecord)
                .toList();
    }

    @Override
    public List<WorkspaceMemberRecord> findMembershipsByUserUuid(UUID userUuid) {
        return memberRepository.findAllByUserUuid(userUuid).stream()
                .map(this::toMemberRecord)
                .toList();
    }

    @Override
    public Optional<WorkspaceMemberRecord> findMember(UUID workspaceId, UUID userUuid) {
        return memberRepository.findByWorkspaceIdAndUserUuid(workspaceId, userUuid)
                .map(this::toMemberRecord);
    }

    @Override
    public WorkspaceMemberRecord saveMember(WorkspaceMemberRecord member) {
        WorkspaceMemberJpaEntity entity = WorkspaceMemberJpaEntity.builder()
                .id(member.id() != null ? member.id() : UUID.randomUUID())
                .workspaceId(member.workspaceId())
                .userUuid(member.userUuid())
                .username(member.username())
                .email(member.email())
                .role(member.role())
                .joinedAt(member.joinedAt())
                .build();
        return toMemberRecord(memberRepository.save(entity));
    }

    @Override
    @Transactional
    public void deleteMember(UUID workspaceId, UUID userUuid) {
        memberRepository.deleteByWorkspaceIdAndUserUuid(workspaceId, userUuid);
    }

    @Override
    public List<WorkspaceInvitationRecord> findInvitationsByWorkspaceId(UUID workspaceId) {
        return invitationRepository.findAllByWorkspaceIdOrderByCreatedAtDesc(workspaceId).stream()
                .map(this::toInvitationRecord)
                .toList();
    }

    @Override
    public List<WorkspaceInvitationRecord> findInvitationsByEmail(String email) {
        if (email == null || email.isBlank()) {
            return List.of();
        }
        return invitationRepository.findAllByInvitedEmailIgnoreCaseOrderByCreatedAtDesc(email.trim()).stream()
                .map(this::toInvitationRecord)
                .toList();
    }

    @Override
    public Optional<WorkspaceInvitationRecord> findInvitationByToken(String token) {
        return invitationRepository.findByToken(token).map(this::toInvitationRecord);
    }

    @Override
    public Optional<WorkspaceInvitationRecord> findInvitationById(UUID id) {
        return invitationRepository.findById(id).map(this::toInvitationRecord);
    }

    @Override
    public WorkspaceInvitationRecord saveInvitation(WorkspaceInvitationRecord invitation) {
        WorkspaceInvitationJpaEntity entity = WorkspaceInvitationJpaEntity.builder()
                .id(invitation.id() != null ? invitation.id() : UUID.randomUUID())
                .workspaceId(invitation.workspaceId())
                .invitedEmail(invitation.invitedEmail())
                .role(invitation.role())
                .token(invitation.token())
                .status(invitation.status())
                .invitedByUuid(invitation.invitedByUuid())
                .createdAt(invitation.createdAt())
                .expiresAt(invitation.expiresAt())
                .build();
        return toInvitationRecord(invitationRepository.save(entity));
    }

    @Override
    public void deleteInvitation(UUID id) {
        invitationRepository.deleteById(id);
    }

    private WorkspaceMemberRecord toMemberRecord(WorkspaceMemberJpaEntity e) {
        return new WorkspaceMemberRecord(
                e.getId(), e.getWorkspaceId(), e.getUserUuid(),
                e.getUsername(), e.getEmail(), e.getRole(), e.getJoinedAt()
        );
    }

    private WorkspaceInvitationRecord toInvitationRecord(WorkspaceInvitationJpaEntity e) {
        return new WorkspaceInvitationRecord(
                e.getId(), e.getWorkspaceId(), e.getInvitedEmail(), e.getRole(),
                e.getToken(), e.getStatus(), e.getInvitedByUuid(), e.getCreatedAt(), e.getExpiresAt()
        );
    }
}
