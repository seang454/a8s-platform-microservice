package co.istad.git.dataaccess.mapper;

import co.istad.git.dataaccess.entity.GitIntegrationJpaEntity;
import co.istad.git.domain.aggregate.GitIntegrationAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface GitIntegrationDataAccessMapper {
    GitIntegrationJpaEntity toEntity(GitIntegrationAggregate aggregate);
    GitIntegrationAggregate toDomain(GitIntegrationJpaEntity entity);
}
