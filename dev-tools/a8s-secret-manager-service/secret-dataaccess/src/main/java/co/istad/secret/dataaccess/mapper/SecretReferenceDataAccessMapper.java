package co.istad.secret.dataaccess.mapper;

import co.istad.secret.dataaccess.entity.SecretReferenceJpaEntity;
import co.istad.secret.domain.aggregate.SecretReferenceAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface SecretReferenceDataAccessMapper {
    SecretReferenceJpaEntity toEntity(SecretReferenceAggregate aggregate);
    SecretReferenceAggregate toDomain(SecretReferenceJpaEntity entity);
}
