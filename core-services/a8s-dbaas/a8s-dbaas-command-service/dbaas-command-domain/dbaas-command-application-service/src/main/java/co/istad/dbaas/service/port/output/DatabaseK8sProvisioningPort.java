package co.istad.dbaas.service.port.output;

import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;

public interface DatabaseK8sProvisioningPort {
    void provisionDatabaseInstance(DatabaseDeploymentAggregate deployment, String kubeconfig);
    void deprovisionDatabaseInstance(DatabaseDeploymentAggregate deployment, String kubeconfig);
}
