package co.istad.cluster.dataaccess.mapper;

import co.istad.cluster.dataaccess.entity.ClusterJpaEntity;
import co.istad.cluster.domain.aggregate.ClusterAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface ClusterDataAccessMapper {
    ClusterJpaEntity toEntity(ClusterAggregate aggregate);
    ClusterAggregate toDomain(ClusterJpaEntity entity);
}
