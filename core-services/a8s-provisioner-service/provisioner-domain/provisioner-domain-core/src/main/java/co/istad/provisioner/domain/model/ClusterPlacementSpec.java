package co.istad.provisioner.domain.model;

import java.util.Map;

/**
 * One Cloud or On-Premise Data Center placement inside a Single or Hybrid cluster.
 */
public record ClusterPlacementSpec(
        String providerCode,
        String regionCode,
        String zoneCode,
        String planCode,
        int controlPlaneCount,
        int workerCount,
        Map<String, Object> providerConfigOverrides
) {}
