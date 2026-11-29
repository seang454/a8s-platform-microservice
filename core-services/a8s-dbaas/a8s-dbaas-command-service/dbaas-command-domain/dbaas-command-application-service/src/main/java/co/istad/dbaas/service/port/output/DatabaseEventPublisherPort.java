package co.istad.dbaas.service.port.output;

import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;

public interface DatabaseEventPublisherPort {
    void publishDatabaseDeployed(DatabaseDeploymentAggregate deployment);
    void publishDatabaseTerminated(DatabaseDeploymentAggregate deployment);
}
