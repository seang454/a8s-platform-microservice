package co.istad.provisioner.domain.model;

import java.util.List;
import java.util.UUID;

/**
 * Unified regional & zonal availability matrix grouped BOTH by Metro (for HYBRID browsing)
 * and by Provider (for SINGLE browsing).
 */
public record CatalogAvailabilityResponse(
        List<MetroAvailability> metros,
        List<ProviderAvailability> providers
) {
    public record MetroAvailability(
            String metroGroup,
            String displayName,
            int providerCount,
            int totalZones,
            boolean hybridCapable,
            List<MetroProviderRegion> regions
    ) {}

    public record MetroProviderRegion(
            UUID providerId,
            String providerCode,
            String providerDisplayName,
            String providerKind,
            String modulePath,
            UUID regionId,
            String regionCode,
            String regionDisplayName,
            String countryCode,
            List<String> zones,
            List<ClusterNodePlan> plans
    ) {}

    public record ProviderAvailability(
            UUID providerId,
            String providerCode,
            String providerDisplayName,
            String providerKind,
            String driverType,
            String modulePath,
            List<RegionOption> regions,
            List<ClusterNodePlan> plans
    ) {}

    public record RegionOption(
            UUID regionId,
            String regionCode,
            String displayName,
            String countryCode,
            String metroGroup,
            List<String> zones
    ) {}
}
