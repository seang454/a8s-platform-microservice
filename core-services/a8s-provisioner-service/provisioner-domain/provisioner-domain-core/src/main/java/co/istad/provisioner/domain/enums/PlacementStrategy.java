package co.istad.provisioner.domain.enums;

public enum PlacementStrategy {
    /** Single: all VMs in 1 region/zone. Hybrid: different clouds in the SAME metro region (lowest latency). */
    SAME_REGION_OR_ZONE,
    /** User-defined rows mixing same-zone and multi-zone / multi-cloud VM counts. */
    CUSTOM_SPLIT,
    /** User selects N zones/regions; system places VMs 1-per-zone round-robin (anti-affinity HA). */
    SPREAD_ACROSS_ZONES,
    /** System randomly & evenly distributes VMs across healthy zones (guaranteeing >= 2 providers in HYBRID). */
    RANDOM_BALANCED
}
