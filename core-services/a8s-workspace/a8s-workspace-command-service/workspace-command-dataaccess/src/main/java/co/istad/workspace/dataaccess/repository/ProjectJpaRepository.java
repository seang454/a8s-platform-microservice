package co.istad.workspace.dataaccess.repository;

import co.istad.workspace.dataaccess.entity.ProjectJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ProjectJpaRepository extends JpaRepository<ProjectJpaEntity, UUID> {
    List<ProjectJpaEntity> findAllByWorkspaceId(UUID workspaceId);
}
