package co.istad.orchestrator.dataaccess.mapper;

import co.istad.orchestrator.dataaccess.entity.DeploymentPipelineJpaEntity;
import co.istad.orchestrator.domain.aggregate.DeploymentPipelineAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface DeploymentPipelineDataAccessMapper {
    DeploymentPipelineJpaEntity toEntity(DeploymentPipelineAggregate aggregate);
    DeploymentPipelineAggregate toDomain(DeploymentPipelineJpaEntity entity);
}
