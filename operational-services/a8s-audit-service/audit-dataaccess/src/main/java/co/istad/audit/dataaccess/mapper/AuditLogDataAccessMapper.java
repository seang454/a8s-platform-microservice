package co.istad.audit.dataaccess.mapper;

import co.istad.audit.dataaccess.document.AuditLogDocument;
import co.istad.audit.domain.aggregate.AuditLogAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface AuditLogDataAccessMapper {
    AuditLogDocument toDocument(AuditLogAggregate aggregate);
    AuditLogAggregate toDomain(AuditLogDocument doc);
}
