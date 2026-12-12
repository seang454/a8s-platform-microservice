package co.istad.provisioner.domain.model;

import co.istad.provisioner.domain.enums.ClusterEngine;
import co.istad.provisioner.domain.enums.PlacementStrategy;
import co.istad.provisioner.domain.enums.TopologyMode;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resolved VM-by-VM placement plan, WireGuard requirement, live cost, and HA/security advisories.
 */
public record PlacementPlanPreview(
        TopologyMode topologyMode,
        ClusterEngine clusterEngine,
        PlacementStrategy placementStrategy,
        ClusterSecurityConfig resolvedSecurity,
        boolean wireguardRequired,
        int totalControlPlanes,
        int totalWorkers,
        QuorumInfo quorum,
        List<ResolvedNodePreview> nodes,
        List<ClusterPlacementSpec> placements,
        BigDecimal estimatedHourlyUsd,
        BigDecimal estimatedMonthlyUsd,
        int extraPublicIpCount,
        BigDecimal publicIpHourlyUsd,
        BigDecimal publicIpMonthlyUsd,
        List<String> warnings,
        List<String> securityFeatures
) {
    /**
     * Live etcd Raft Quorum calculation for Control-Plane (Master) nodes.
     * Workers are non-voting and do not affect quorum.
     * When an even number of Masters is chosen (2, 4, 6), A8S automatically runs etcd on the
     * largest odd subset (1, 3, 5) and configures the extra Master as a stateless API/Control-Plane
     * node to prevent split-brain ties and pass Kubespray's odd-etcd check with zero extra VMs.
     * Always advisory — never blocks cluster creation.
     */
    public record QuorumInfo(
            int totalMasters,
            int votingNodes,
            int statelessControlPlanes,
            int quorumRequired,
            int faultTolerance,
            String status,
            boolean haCapable,
            String recommendation
    ) {
        public static QuorumInfo calculate(int masterCount) {
            int total = Math.max(1, masterCount);
            boolean isOdd = (total % 2 == 1);
            int etcdVoters = isOdd ? total : Math.max(1, total - 1);
            int stateless = total - etcdVoters;
            int quorum = (etcdVoters / 2) + 1;
            int faultTolerance = etcdVoters - quorum;
            if (total == 1) {
                return new QuorumInfo(
                        total,
                        etcdVoters,
                        stateless,
                        quorum,
                        faultTolerance,
                        "SINGLE_NODE",
                        false,
                        "Single master (0 fault tolerance). Ideal for Dev/Sandbox; use 3 masters for HA."
                );
            }
            if (!isOdd) {
                int recommended = total + 1;
                String statelessName = String.format("master%02d", total);
                return new QuorumInfo(
                        total,
                        etcdVoters,
                        stateless,
                        quorum,
                        faultTolerance,
                        "SUBOPTIMAL_EVEN",
                        faultTolerance >= 1,
                        "Even master count (" + total + "): A8S automatically runs " + etcdVoters
                                + " odd etcd voter(s) (" + quorum + "/" + etcdVoters + " quorum, survives "
                                + faultTolerance + " lost voter, no split-brain tie) + " + stateless
                                + " stateless API Master (" + statelessName + "). Recommend " + recommended
                                + " masters if you need higher fault tolerance."
                );
            }
            return new QuorumInfo(
                    total,
                    etcdVoters,
                    stateless,
                    quorum,
                    faultTolerance,
                    "OPTIMAL_HA",
                    true,
                    "Optimal odd Raft quorum: all " + total + " masters vote in etcd and survive up to "
                            + faultTolerance + " lost master node(s) with zero control-plane downtime."
            );
        }
    }

    public record ResolvedNodePreview(
            String nodeName,
            String role,
            String providerCode,
            String providerDisplayName,
            String providerKind,
            String metroGroup,
            String regionCode,
            String zoneCode,
            String planCode,
            String instanceType,
            boolean publicIpEnabled,
            BigDecimal hourlyUsd,
            BigDecimal monthlyUsd
    ) {}
}
