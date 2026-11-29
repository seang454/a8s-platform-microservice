package co.istad.cluster.service.dto;

public record ClusterPreflightReport(
        int schedulableNodes,
        long allocatableCpuMillis,
        long allocatableMemMiB,
        long requestedCpuMillis,
        long requestedMemMiB,
        long availableCpuMillis,
        long availableMemMiB,
        boolean hasSufficientCapacity,
        String summary
) {
}
