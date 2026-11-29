package co.istad.dbaas.query.service.port.input;

import co.istad.dbaas.domain.event.DatabaseDeployedEvent;
import co.istad.dbaas.domain.event.DatabaseTerminatedEvent;

public interface DatabaseMessageListener {
    void onDatabaseDeployedEvent(DatabaseDeployedEvent event);
    void onDatabaseTerminatedEvent(DatabaseTerminatedEvent event);
}
