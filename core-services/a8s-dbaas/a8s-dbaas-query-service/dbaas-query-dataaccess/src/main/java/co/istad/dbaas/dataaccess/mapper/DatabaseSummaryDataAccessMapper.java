package co.istad.dbaas.dataaccess.mapper;

import co.istad.dbaas.dataaccess.entity.DatabaseSummaryJpaEntity;
import co.istad.dbaas.domain.aggregate.DatabaseSummaryProjection;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface DatabaseSummaryDataAccessMapper {
    DatabaseSummaryJpaEntity toEntity(DatabaseSummaryProjection projection);
    DatabaseSummaryProjection toDomain(DatabaseSummaryJpaEntity entity);
}
