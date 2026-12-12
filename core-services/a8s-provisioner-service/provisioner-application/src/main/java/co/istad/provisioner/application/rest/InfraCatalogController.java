package co.istad.provisioner.application.rest;

import co.istad.provisioner.domain.model.CatalogAvailabilityResponse;
import co.istad.provisioner.domain.model.ClusterNodePlan;
import co.istad.provisioner.domain.model.InfraMetro;
import co.istad.provisioner.domain.model.InfraProvider;
import co.istad.provisioner.domain.model.InfraRegion;
import co.istad.provisioner.domain.model.ProviderInstanceType;
import co.istad.provisioner.service.port.input.InfraCatalogUseCase;
import co.istad.provisioner.service.port.input.PlacementPlannerUseCase;
import co.istad.provisioner.service.port.output.ProvisionerDiscoveryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provisioner")
@RequiredArgsConstructor
public class InfraCatalogController {

    private final InfraCatalogUseCase catalogUseCase;
    private final PlacementPlannerUseCase placementPlannerUseCase;

    @Autowired(required = false)
    private ProvisionerDiscoveryPort discoveryPort;

    @GetMapping("/catalog/availability")
    public ResponseEntity<CatalogAvailabilityResponse> getCatalogAvailability() {
        return ResponseEntity.ok(placementPlannerUseCase.getCatalogAvailability());
    }

    @GetMapping("/discovery")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ProvisionerDiscoveryPort.DiscoveryResult> discover() {
        if (discoveryPort == null) {
            return ResponseEntity.ok(new ProvisionerDiscoveryPort.DiscoveryResult(List.of(), List.of()));
        }
        return ResponseEntity.ok(discoveryPort.discover());
    }

    @GetMapping("/providers")
    public ResponseEntity<List<InfraProvider>> listProviders(
            @RequestParam(defaultValue = "true") boolean onlyEnabled
    ) {
        return ResponseEntity.ok(catalogUseCase.listProviders(onlyEnabled));
    }

    @PostMapping("/providers")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<InfraProvider> registerProvider(@RequestBody InfraProvider provider) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogUseCase.registerProvider(provider));
    }

    @PatchMapping("/providers/{providerId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<InfraProvider> updateProvider(
            @PathVariable UUID providerId,
            @RequestBody InfraProvider patch
    ) {
        return ResponseEntity.ok(catalogUseCase.updateProvider(providerId, patch));
    }

    @DeleteMapping("/providers/{providerId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> deleteProvider(@PathVariable UUID providerId) {
        catalogUseCase.deleteProvider(providerId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/providers/{providerId}/regions")
    public ResponseEntity<List<InfraRegion>> listRegions(
            @PathVariable UUID providerId,
            @RequestParam(defaultValue = "true") boolean onlyEnabled
    ) {
        return ResponseEntity.ok(catalogUseCase.listRegionsByProvider(providerId, onlyEnabled));
    }

    @PostMapping("/providers/{providerId}/regions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<InfraRegion> registerRegion(
            @PathVariable UUID providerId,
            @RequestBody InfraRegion region
    ) {
        region.setProviderId(providerId);
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogUseCase.registerRegion(region));
    }

    @PatchMapping("/regions/{regionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<InfraRegion> updateRegion(
            @PathVariable UUID regionId,
            @RequestBody InfraRegion patch
    ) {
        return ResponseEntity.ok(catalogUseCase.updateRegion(regionId, patch));
    }

    @DeleteMapping("/regions/{regionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> deleteRegion(@PathVariable UUID regionId) {
        catalogUseCase.deleteRegion(regionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/plans")
    public ResponseEntity<List<ClusterNodePlan>> listNodePlans(
            @RequestParam(required = false) UUID providerId,
            @RequestParam(defaultValue = "true") boolean onlyEnabled
    ) {
        return ResponseEntity.ok(catalogUseCase.listNodePlans(providerId, onlyEnabled));
    }

    @PostMapping("/plans")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ClusterNodePlan> registerNodePlan(@RequestBody ClusterNodePlan plan) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogUseCase.registerNodePlan(plan));
    }

    @PatchMapping("/plans/{planId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ClusterNodePlan> updateNodePlan(
            @PathVariable UUID planId,
            @RequestBody ClusterNodePlan patch
    ) {
        return ResponseEntity.ok(catalogUseCase.updateNodePlan(planId, patch));
    }

    @DeleteMapping("/plans/{planId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> deleteNodePlan(@PathVariable UUID planId) {
        catalogUseCase.deleteNodePlan(planId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/instance-types")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<ProviderInstanceType>> listInstanceTypes(
            @RequestParam(required = false) UUID providerId) {
        return ResponseEntity.ok(catalogUseCase.listInstanceTypes(providerId));
    }

    @PostMapping("/instance-types")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ProviderInstanceType> registerInstanceType(
            @RequestBody ProviderInstanceType instanceType) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogUseCase.registerInstanceType(instanceType));
    }

    @PatchMapping("/instance-types/{instanceTypeId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ProviderInstanceType> updateInstanceType(
            @PathVariable UUID instanceTypeId,
            @RequestBody ProviderInstanceType patch) {
        return ResponseEntity.ok(catalogUseCase.updateInstanceType(instanceTypeId, patch));
    }

    @DeleteMapping("/instance-types/{instanceTypeId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> deleteInstanceType(@PathVariable UUID instanceTypeId) {
        catalogUseCase.deleteInstanceType(instanceTypeId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/metros")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<InfraMetro>> listMetros() {
        return ResponseEntity.ok(catalogUseCase.listMetros());
    }

    @PostMapping("/metros")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<InfraMetro> registerMetro(@RequestBody InfraMetro metro) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogUseCase.registerMetro(metro));
    }

    @PatchMapping("/metros/{metroId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<InfraMetro> updateMetro(
            @PathVariable UUID metroId,
            @RequestBody InfraMetro patch) {
        return ResponseEntity.ok(catalogUseCase.updateMetro(metroId, patch));
    }

    @DeleteMapping("/metros/{metroId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> deleteMetro(@PathVariable UUID metroId) {
        catalogUseCase.deleteMetro(metroId);
        return ResponseEntity.noContent().build();
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<java.util.Map<String, String>> handleConflict(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(java.util.Map.of("detail", ex.getMessage() != null ? ex.getMessage() : "Resource is in use."));
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<java.util.Map<String, String>> handleDataIntegrity(org.springframework.dao.DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(java.util.Map.of("detail", "Cannot delete because existing or historical cluster records still reference this item."));
    }
}
