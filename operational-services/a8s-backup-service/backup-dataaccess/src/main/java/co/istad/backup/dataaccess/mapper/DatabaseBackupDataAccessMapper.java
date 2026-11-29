package co.istad.backup.dataaccess.mapper;

import co.istad.backup.dataaccess.entity.DatabaseBackupJpaEntity;
import co.istad.backup.domain.aggregate.DatabaseBackupAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface DatabaseBackupDataAccessMapper {
    DatabaseBackupJpaEntity toEntity(DatabaseBackupAggregate aggregate);
    DatabaseBackupAggregate toDomain(DatabaseBackupJpaEntity entity);
}
