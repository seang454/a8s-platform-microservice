package co.istad.workspace.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "workspace_members",
        uniqueConstraints = @UniqueConstraint(columnNames = {"workspace_id", "user_uuid"})
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkspaceMemberJpaEntity {

    @Id
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "user_uuid", nullable = false)
    private UUID userUuid;

    @Column(name = "username", length = 128)
    private String username;

    @Column(name = "email", length = 256)
    private String email;

    @Column(name = "role", nullable = false, length = 32)
    private String role;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;
}
