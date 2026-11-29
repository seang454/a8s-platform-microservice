package co.istad.notification.dataaccess.repository;

import co.istad.notification.dataaccess.entity.NotificationJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface NotificationJpaRepository extends JpaRepository<NotificationJpaEntity, UUID> {

    List<NotificationJpaEntity> findByUserUuidOrderByCreatedAtDesc(UUID userUuid);

    long countByUserUuidAndIsReadFalse(UUID userUuid);
}
