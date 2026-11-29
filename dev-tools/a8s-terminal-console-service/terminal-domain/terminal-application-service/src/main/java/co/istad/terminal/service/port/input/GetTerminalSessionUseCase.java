package co.istad.terminal.service.port.input;

import co.istad.terminal.domain.aggregate.TerminalSessionAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetTerminalSessionUseCase {
    Optional<TerminalSessionAggregate> getSessionById(UUID id);
    List<TerminalSessionAggregate> getSessionsByUserUuid(UUID userUuid);
}
