package co.istad.monitoring.dataaccess.mapper;

import co.istad.monitoring.dataaccess.entity.AlertRuleRedisHash;
import co.istad.monitoring.domain.aggregate.AlertRuleAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface AlertRuleDataAccessMapper {
    AlertRuleRedisHash toHash(AlertRuleAggregate aggregate);
    AlertRuleAggregate toDomain(AlertRuleRedisHash hash);
}
