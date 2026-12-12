package co.istad.provisioner.dataaccess.repository;

import co.istad.provisioner.dataaccess.entity.InfraMetroJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InfraMetroJpaRepository extends JpaRepository<InfraMetroJpaEntity, UUID> {
    List<InfraMetroJpaEntity> findAllByOrderByCodeAsc();
    Optional<InfraMetroJpaEntity> findByCodeIgnoreCase(String code);
}
