package co.istad.git.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GitProviderConnection {
    private UUID id;
    private UUID userUuid;
    private String provider;
    private String installationId;
    private String accessToken;
    private String refreshToken;
    private String accessLevel;
    private String accountLogin;
    private Instant createdAt;
    private Instant updatedAt;
}
