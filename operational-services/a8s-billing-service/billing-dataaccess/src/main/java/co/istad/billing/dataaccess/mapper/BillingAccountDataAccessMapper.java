package co.istad.billing.dataaccess.mapper;

import co.istad.billing.dataaccess.entity.BillingAccountJpaEntity;
import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface BillingAccountDataAccessMapper {
    BillingAccountJpaEntity toEntity(BillingAccountAggregate aggregate);
    BillingAccountAggregate toDomain(BillingAccountJpaEntity entity);
}
