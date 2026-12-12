package co.istad.provisioner.service.port.input;

import co.istad.provisioner.domain.model.CatalogAvailabilityResponse;
import co.istad.provisioner.domain.model.PlacementPlanPreview;
import co.istad.provisioner.domain.model.PlacementPlanRequest;

public interface PlacementPlannerUseCase {
    CatalogAvailabilityResponse getCatalogAvailability();
    PlacementPlanPreview buildPlacementPlan(PlacementPlanRequest request);
}
