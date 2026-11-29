package co.istad.dns.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record DeleteDnsRecordCommand(
        @TargetAggregateIdentifier
        UUID recordId
) {}
