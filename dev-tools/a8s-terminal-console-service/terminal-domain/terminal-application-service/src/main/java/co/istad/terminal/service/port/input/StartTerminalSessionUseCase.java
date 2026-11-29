package co.istad.terminal.service.port.input;

import co.istad.terminal.domain.aggregate.TerminalSessionAggregate;

import java.util.UUID;

public interface StartTerminalSessionUseCase {
    TerminalSessionAggregate startSession(StartTerminalSessionCommand command);

    record StartTerminalSessionCommand(
            UUID userUuid,
            UUID clusterId,
            String namespace,
            String podName,
            String containerName
    ) {}
}
