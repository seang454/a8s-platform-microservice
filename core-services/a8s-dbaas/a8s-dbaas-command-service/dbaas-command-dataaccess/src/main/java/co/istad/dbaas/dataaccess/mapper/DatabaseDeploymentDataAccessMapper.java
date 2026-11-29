package co.istad.dbaas.dataaccess.mapper;

import co.istad.dbaas.dataaccess.entity.DatabaseDeploymentJpaEntity;
import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface DatabaseDeploymentDataAccessMapper {

    @Mapping(target = "resourceProfile", source = "profile")
    DatabaseDeploymentJpaEntity toEntity(DatabaseDeploymentAggregate aggregate);

    @Mapping(target = "profile", source = "resourceProfile")
    DatabaseDeploymentAggregate toDomain(DatabaseDeploymentJpaEntity entity);
}
