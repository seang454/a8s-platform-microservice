package co.istad.provisioner.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfraRegion {
    private UUID id;
    private UUID providerId;
    private String code;
    private String displayName;
    private String countryCode;
    /** Normalized metro / geography key used to group matching regions across multiple clouds (e.g. SINGAPORE, TOKYO, PHNOM_PENH). */
    private String metroGroup;
    /** Available zones inside this region (e.g. ["asia-southeast1-a", "asia-southeast1-b", "asia-southeast1-c"]). */
    private List<String> zones;
    private Map<String, Object> regionConfig;
    private boolean enabled;
    private Instant createdAt;
}
