package co.istad.provisioner.domain.model;

import co.istad.provisioner.domain.enums.DriverType;
import co.istad.provisioner.domain.enums.ProviderKind;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfraProvider {
    private UUID id;
    private String code;
    private String displayName;
    private ProviderKind providerKind;
    private DriverType driverType;
    private String modulePath;
    private String credentialsSecretRef;
    private Map<String, Object> providerConfig;
    private boolean enabled;
    private Instant createdAt;
    private Instant updatedAt;
}
