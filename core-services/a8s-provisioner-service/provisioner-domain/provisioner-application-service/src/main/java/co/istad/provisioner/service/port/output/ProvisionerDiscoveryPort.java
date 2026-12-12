package co.istad.provisioner.service.port.output;

import java.util.List;

/**
 * Hexagonal Output Port for discovering available infrastructure secret key names
 * (never secret values) and OpenTofu module folders.
 */
public interface ProvisionerDiscoveryPort {

    record DiscoveredSecretKey(
            String key,
            String suggestedKind,
            boolean configured
    ) {}

    record DiscoveredModule(
            String folderName,
            String suggestedKind
    ) {}

    record DiscoveryResult(
            List<DiscoveredSecretKey> secretKeys,
            List<DiscoveredModule> modules
    ) {}

    DiscoveryResult discover();
}
