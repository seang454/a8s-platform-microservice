package co.istad.workspace.dataaccess.mapper;

import co.istad.workspace.dataaccess.entity.ProjectJpaEntity;
import co.istad.workspace.domain.aggregate.ProjectAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ProjectDataAccessMapper {
    ProjectJpaEntity toEntity(ProjectAggregate aggregate);
    ProjectAggregate toDomain(ProjectJpaEntity entity);
}
