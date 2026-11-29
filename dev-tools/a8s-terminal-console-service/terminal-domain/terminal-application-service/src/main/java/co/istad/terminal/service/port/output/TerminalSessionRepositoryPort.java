package co.istad.terminal.service.port.output;

import co.istad.terminal.domain.aggregate.TerminalSessionAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TerminalSessionRepositoryPort {
    TerminalSessionAggregate save(TerminalSessionAggregate aggregate);
    Optional<TerminalSessionAggregate> findById(UUID id);
    List<TerminalSessionAggregate> findAllByUserUuid(UUID userUuid);
    List<TerminalSessionAggregate> findAllByClusterId(UUID clusterId);
    void deleteById(UUID id);
}
