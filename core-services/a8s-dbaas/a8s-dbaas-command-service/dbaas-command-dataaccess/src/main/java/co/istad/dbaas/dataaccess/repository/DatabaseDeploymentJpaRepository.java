package co.istad.dbaas.dataaccess.repository;

import co.istad.dbaas.dataaccess.entity.DatabaseDeploymentJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DatabaseDeploymentJpaRepository extends JpaRepository<DatabaseDeploymentJpaEntity, UUID> {
    List<DatabaseDeploymentJpaEntity> findAllByWorkspaceId(UUID workspaceId);
}
