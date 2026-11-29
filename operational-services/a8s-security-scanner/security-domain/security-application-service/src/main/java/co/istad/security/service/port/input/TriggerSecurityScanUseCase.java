package co.istad.security.service.port.input;

import co.istad.security.domain.aggregate.SecurityScanJobAggregate;
import co.istad.security.domain.enums.ScannerType;

import java.util.UUID;

public interface TriggerSecurityScanUseCase {
    SecurityScanJobAggregate triggerScan(TriggerScanCommand command);

    record TriggerScanCommand(
            UUID projectId,
            String containerImage,
            ScannerType scannerType
    ) {}
}
