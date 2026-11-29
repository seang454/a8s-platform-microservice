package co.istad.billing.service;

import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import co.istad.billing.service.port.input.CreateBillingAccountUseCase;
import co.istad.billing.service.port.input.GetBillingAccountUseCase;
import co.istad.billing.service.port.output.BillingAccountRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class BillingAccountApplicationServiceImpl implements CreateBillingAccountUseCase, GetBillingAccountUseCase {

    private final BillingAccountRepositoryPort repositoryPort;

    @Override
    public BillingAccountAggregate createBillingAccount(CreateBillingAccountCommand command) {
        BillingAccountAggregate account = BillingAccountAggregate.createFreeAccount(
                command.workspaceId(),
                command.userUuid()
        );
        return repositoryPort.save(account);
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
