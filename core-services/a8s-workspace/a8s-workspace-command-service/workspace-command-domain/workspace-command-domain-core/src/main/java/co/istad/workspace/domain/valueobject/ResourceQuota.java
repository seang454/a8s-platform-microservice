package co.istad.workspace.domain.valueobject;

import co.istad.a8scommoncore.domain.ValueObject;

public record ResourceQuota(
    String maxCpu,
    String maxMemory,
    String maxStorage
) implements ValueObject {

    public static ResourceQuota defaultFreeTier() {
        return new ResourceQuota("2", "4Gi", "20Gi");
    }

    public static ResourceQuota proTier() {
        return new ResourceQuota("8", "16Gi", "100Gi");
    }
}
