package co.istad.terminal.infrastructure.adapter;

import co.istad.terminal.domain.aggregate.TerminalSessionAggregate;
import co.istad.terminal.service.port.output.TerminalSessionRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
public class TerminalSessionInMemoryAdapter implements TerminalSessionRepositoryPort {

    private final Map<UUID, TerminalSessionAggregate> sessions = new ConcurrentHashMap<>();

    @Override
    public TerminalSessionAggregate save(TerminalSessionAggregate aggregate) {
        sessions.put(aggregate.getId(), aggregate);
        return aggregate;
    }

    @Override
    public Optional<TerminalSessionAggregate> findById(UUID id) {
        return Optional.ofNullable(sessions.get(id));
    }

    @Override
    public List<TerminalSessionAggregate> findAllByUserUuid(UUID userUuid) {
        return sessions.values().stream()
                .filter(s -> userUuid.equals(s.getUserUuid()))
                .collect(Collectors.toList());
    }

    @Override
    public List<TerminalSessionAggregate> findAllByClusterId(UUID clusterId) {
        return sessions.values().stream()
                .filter(s -> clusterId.equals(s.getClusterId()))
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(UUID id) {
        sessions.remove(id);
    }
}
