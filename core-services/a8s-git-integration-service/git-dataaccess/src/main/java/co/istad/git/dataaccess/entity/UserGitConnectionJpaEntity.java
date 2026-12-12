package co.istad.git.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_git_connections")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserGitConnectionJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_uuid", nullable = false)
    private UUID userUuid;

    @Column(name = "provider", nullable = false, length = 32)
    private String provider;

    @Column(name = "installation_id", length = 64)
    private String installationId;

    @Column(name = "access_token", columnDefinition = "TEXT")
    private String accessToken;

    @Column(name = "refresh_token", columnDefinition = "TEXT")
    private String refreshToken;

    @Column(name = "access_level", nullable = false, length = 16)
    private String accessLevel;

    @Column(name = "account_login", length = 120)
    private String accountLogin;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
