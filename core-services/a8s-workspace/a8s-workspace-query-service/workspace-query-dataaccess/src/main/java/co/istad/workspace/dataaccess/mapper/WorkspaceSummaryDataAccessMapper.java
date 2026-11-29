package co.istad.workspace.dataaccess.mapper;

import co.istad.workspace.dataaccess.entity.WorkspaceSummaryJpaEntity;
import co.istad.workspace.domain.aggregate.WorkspaceSummaryProjection;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface WorkspaceSummaryDataAccessMapper {
    WorkspaceSummaryJpaEntity toEntity(WorkspaceSummaryProjection projection);
    WorkspaceSummaryProjection toDomain(WorkspaceSummaryJpaEntity entity);
}
