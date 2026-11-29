package co.istad.orchestrator.dataaccess.repository;

import co.istad.orchestrator.dataaccess.entity.DeploymentPipelineJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DeploymentPipelineJpaRepository extends JpaRepository<DeploymentPipelineJpaEntity, UUID> {
    List<DeploymentPipelineJpaEntity> findAllByProjectId(UUID projectId);
    List<DeploymentPipelineJpaEntity> findAllByClusterId(UUID clusterId);
}
