package co.istad.notification.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record MarkNotificationAsReadCommand(
        @TargetAggregateIdentifier
        UUID notificationId
) {}
