package co.istad.dns.application.rest;

import co.istad.dns.application.dto.CreateDnsRecordRequest;
import co.istad.dns.application.dto.DnsRecordResponse;
import co.istad.dns.domain.aggregate.DnsRecordAggregate;
import co.istad.dns.service.port.input.CreateDnsRecordUseCase;
import co.istad.dns.service.port.input.GetDnsRecordUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/dns-records")
@RequiredArgsConstructor
public class DnsRecordController {

    private final CreateDnsRecordUseCase createDnsRecordUseCase;
    private final GetDnsRecordUseCase getDnsRecordUseCase;

    @PostMapping
    public ResponseEntity<DnsRecordResponse> createDnsRecord(@Valid @RequestBody CreateDnsRecordRequest request) {
        CreateDnsRecordUseCase.CreateDnsRecordCommand cmd = new CreateDnsRecordUseCase.CreateDnsRecordCommand(
                request.workspaceId(),
                request.clusterId(),
                request.hostname(),
                request.type(),
                request.targetValue(),
                request.ttl(),
                request.proxied()
        );
        DnsRecordAggregate created = createDnsRecordUseCase.createDnsRecord(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(DnsRecordResponse.fromDomain(created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DnsRecordResponse> getDnsRecord(@PathVariable UUID id) {
        return getDnsRecordUseCase.getDnsRecordById(id)
                .map(DnsRecordResponse::fromDomain)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<DnsRecordResponse>> getByWorkspaceId(@PathVariable UUID workspaceId) {
        List<DnsRecordResponse> list = getDnsRecordUseCase.getDnsRecordsByWorkspaceId(workspaceId)
                .stream()
                .map(DnsRecordResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
