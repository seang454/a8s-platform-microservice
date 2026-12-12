package co.istad.git.service.port.input;

import java.util.Map;
import java.util.UUID;

public interface GitProviderAccountUseCase {
    Map<String, Object> getProviderState(UUID userUuid, String provider);
    Map<String, Object> getProviderAccessToken(UUID userUuid, String provider);
    Map<String, Object> connectProvider(
            UUID userUuid,
            String provider,
            String installationId,
            String code,
            String redirectUri,
            String accessLevel
    );
    void disconnectProvider(UUID userUuid, String provider);
}
