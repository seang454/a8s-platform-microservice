package co.istad.dbaas.domain.aggregate;

import co.istad.a8scommoncore.domain.BaseEntity;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class DatabaseSummaryProjection extends BaseEntity<UUID> {

    private UUID workspaceId;
    private String name;
    private String engine;
    private String version;
    private String topology;
    private String status;
    private String host;
    private int port;
}
