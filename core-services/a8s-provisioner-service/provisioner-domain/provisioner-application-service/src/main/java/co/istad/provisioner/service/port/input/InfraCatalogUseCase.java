package co.istad.provisioner.service.port.input;

import co.istad.provisioner.domain.model.ClusterNodePlan;
import co.istad.provisioner.domain.model.InfraMetro;
import co.istad.provisioner.domain.model.InfraProvider;
import co.istad.provisioner.domain.model.InfraRegion;
import co.istad.provisioner.domain.model.ProviderInstanceType;

import java.util.List;
import java.util.UUID;

public interface InfraCatalogUseCase {
    InfraProvider registerProvider(InfraProvider provider);
    InfraProvider updateProvider(UUID id, InfraProvider patch);
    void deleteProvider(UUID id);
    List<InfraProvider> listProviders(boolean onlyEnabled);
    InfraRegion registerRegion(InfraRegion region);
    InfraRegion updateRegion(UUID id, InfraRegion patch);
    void deleteRegion(UUID id);
    List<InfraRegion> listRegionsByProvider(UUID providerId, boolean onlyEnabled);
    ClusterNodePlan registerNodePlan(ClusterNodePlan plan);
    ClusterNodePlan updateNodePlan(UUID id, ClusterNodePlan patch);
    void deleteNodePlan(UUID id);
    List<ClusterNodePlan> listNodePlans(UUID providerId, boolean onlyEnabled);

    ProviderInstanceType registerInstanceType(ProviderInstanceType instanceType);
    ProviderInstanceType updateInstanceType(UUID id, ProviderInstanceType patch);
    List<ProviderInstanceType> listInstanceTypes(UUID providerId);
    void deleteInstanceType(UUID id);

    InfraMetro registerMetro(InfraMetro metro);
    InfraMetro updateMetro(UUID id, InfraMetro patch);
    List<InfraMetro> listMetros();
    void deleteMetro(UUID id);
}
