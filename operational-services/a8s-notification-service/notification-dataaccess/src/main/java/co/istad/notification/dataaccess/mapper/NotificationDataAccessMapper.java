package co.istad.notification.dataaccess.mapper;

import co.istad.notification.dataaccess.entity.NotificationJpaEntity;
import co.istad.notification.domain.aggregate.NotificationAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface NotificationDataAccessMapper {

    @Mapping(target = "userUuid", source = "recipient.userUuid")
    @Mapping(target = "email", source = "recipient.email")
    @Mapping(target = "phoneNumber", source = "recipient.phoneNumber")
    NotificationJpaEntity toEntity(NotificationAggregate domain);

    @Mapping(target = "recipient.userUuid", source = "userUuid")
    @Mapping(target = "recipient.email", source = "email")
    @Mapping(target = "recipient.phoneNumber", source = "phoneNumber")
    NotificationAggregate toDomain(NotificationJpaEntity entity);
}
