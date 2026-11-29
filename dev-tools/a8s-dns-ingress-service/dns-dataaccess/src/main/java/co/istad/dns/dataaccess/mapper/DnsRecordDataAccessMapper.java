package co.istad.dns.dataaccess.mapper;

import co.istad.dns.dataaccess.entity.DnsRecordJpaEntity;
import co.istad.dns.domain.aggregate.DnsRecordAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface DnsRecordDataAccessMapper {
    DnsRecordJpaEntity toEntity(DnsRecordAggregate aggregate);
    DnsRecordAggregate toDomain(DnsRecordJpaEntity entity);
}
