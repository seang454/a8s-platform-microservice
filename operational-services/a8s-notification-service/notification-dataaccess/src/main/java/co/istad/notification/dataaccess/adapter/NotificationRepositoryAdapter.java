package co.istad.notification.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.notification.dataaccess.entity.NotificationJpaEntity;
import co.istad.notification.dataaccess.mapper.NotificationDataAccessMapper;
import co.istad.notification.dataaccess.repository.NotificationJpaRepository;
import co.istad.notification.domain.aggregate.NotificationAggregate;
import co.istad.notification.service.port.output.NotificationRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class NotificationRepositoryAdapter implements NotificationRepositoryPort {

    private final NotificationJpaRepository repository;
    private final NotificationDataAccessMapper mapper;

    

    @Override
    public NotificationAggregate save(NotificationAggregate notification) {
        NotificationJpaEntity entity = mapper.toEntity(notification);
        NotificationJpaEntity saved = repository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<NotificationAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<NotificationAggregate> findByUserUuid(UUID userUuid) {
        return repository.findByUserUuidOrderByCreatedAtDesc(userUuid)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public long countUnreadByUserUuid(UUID userUuid) {
        return repository.countByUserUuidAndIsReadFalse(userUuid);
    }
}
