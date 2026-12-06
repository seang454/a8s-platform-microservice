package co.istad.billing.service;

import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import co.istad.billing.service.port.input.CreateBillingAccountUseCase;
import co.istad.billing.service.port.input.GetBillingAccountUseCase;
import co.istad.billing.service.port.output.BillingAccountRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class BillingAccountApplicationServiceImpl implements CreateBillingAccountUseCase, GetBillingAccountUseCase {

    private final BillingAccountRepositoryPort repositoryPort;
    private final CommandGateway commandGateway;

    @Override
    public BillingAccountAggregate createBillingAccount(CreateBillingAccountCommand command) {
        UUID accountId = UUID.randomUUID();
        co.istad.billing.domain.command.CreateBillingAccountCommand axonCommand =
                new co.istad.billing.domain.command.CreateBillingAccountCommand(
                        accountId,
                        command.workspaceId(),
                        command.userUuid(),
                        "FREE"
                );
        log.info("Dispatching CreateBillingAccountCommand via Axon CommandGateway for accountId={}", accountId);
        commandGateway.sendAndWait(axonCommand);

        return repositoryPort.findById(accountId).orElseGet(() -> BillingAccountAggregate.builder()
                .id(accountId)
                .workspaceId(command.workspaceId())
                .userUuid(command.userUuid())
                .tierName("FREE")
                .status("ACTIVE")
                .currency("USD")
                .balanceCents(0L)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BillingAccountAggregate> getBillingAccountById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BillingAccountAggregate> getBillingAccountByWorkspaceId(UUID workspaceId) {
        return repositoryPort.findByWorkspaceId(workspaceId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BillingAccountAggregate> getBillingAccountByUserUuid(UUID userUuid) {
        return repositoryPort.findByUserUuid(userUuid);
    }
}
