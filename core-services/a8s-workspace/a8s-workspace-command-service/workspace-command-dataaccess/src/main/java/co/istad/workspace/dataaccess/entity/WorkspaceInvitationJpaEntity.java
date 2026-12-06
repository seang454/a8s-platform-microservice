package co.istad.workspace.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workspace_invitations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkspaceInvitationJpaEntity {

    @Id
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "invited_email", nullable = false, length = 256)
    private String invitedEmail;

    @Column(name = "role", nullable = false, length = 32)
    private String role;

    @Column(name = "token", nullable = false, unique = true, length = 128)
    private String token;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "invited_by_uuid", nullable = false)
    private UUID invitedByUuid;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}
