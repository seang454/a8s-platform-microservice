package co.istad.workspace.dataaccess.mapper;

import co.istad.workspace.dataaccess.entity.WorkspaceJpaEntity;
import co.istad.workspace.domain.aggregate.WorkspaceAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface WorkspaceDataAccessMapper {
    WorkspaceJpaEntity toEntity(WorkspaceAggregate aggregate);
    WorkspaceAggregate toDomain(WorkspaceJpaEntity entity);
}
