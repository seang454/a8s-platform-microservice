package co.istad.dns.application.dto;

import co.istad.dns.domain.enums.DnsRecordType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateDnsRecordRequest(
        @NotNull(message = "Workspace ID is required")
        UUID workspaceId,
        @NotNull(message = "Cluster ID is required")
        UUID clusterId,
        @NotBlank(message = "Hostname is required")
        String hostname,
        DnsRecordType type,
        @NotBlank(message = "Target value is required")
        String targetValue,
        int ttl,
        boolean proxied
) {}
