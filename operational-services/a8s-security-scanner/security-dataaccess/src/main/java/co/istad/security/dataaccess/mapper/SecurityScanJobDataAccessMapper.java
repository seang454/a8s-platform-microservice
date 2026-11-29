package co.istad.security.dataaccess.mapper;

import co.istad.security.dataaccess.document.SecurityScanJobDocument;
import co.istad.security.domain.aggregate.SecurityScanJobAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface SecurityScanJobDataAccessMapper {
    SecurityScanJobDocument toDocument(SecurityScanJobAggregate aggregate);
    SecurityScanJobAggregate toDomain(SecurityScanJobDocument doc);
}
