package co.istad.terminal.service;

import co.istad.terminal.domain.aggregate.TerminalSessionAggregate;
import co.istad.terminal.service.port.input.GetTerminalSessionUseCase;
import co.istad.terminal.service.port.input.StartTerminalSessionUseCase;
import co.istad.terminal.service.port.output.TerminalSessionRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TerminalSessionApplicationServiceImpl implements StartTerminalSessionUseCase, GetTerminalSessionUseCase {

    private final TerminalSessionRepositoryPort repositoryPort;

    @Override
    public TerminalSessionAggregate startSession(StartTerminalSessionCommand command) {
        TerminalSessionAggregate s = TerminalSessionAggregate.startSession(
                command.userUuid(),
                command.clusterId(),
                command.namespace(),
                command.podName(),
                command.containerName()
        );
        return repositoryPort.save(s);
    }

    @Override
    public Optional<TerminalSessionAggregate> getSessionById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    public List<TerminalSessionAggregate> getSessionsByUserUuid(UUID userUuid) {
        return repositoryPort.findAllByUserUuid(userUuid);
    }
}
