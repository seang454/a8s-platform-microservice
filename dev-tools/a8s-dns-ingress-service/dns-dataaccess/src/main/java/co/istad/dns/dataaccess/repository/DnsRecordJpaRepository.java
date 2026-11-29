package co.istad.dns.dataaccess.repository;

import co.istad.dns.dataaccess.entity.DnsRecordJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DnsRecordJpaRepository extends JpaRepository<DnsRecordJpaEntity, UUID> {
    Optional<DnsRecordJpaEntity> findByHostname(String hostname);
    List<DnsRecordJpaEntity> findAllByWorkspaceId(UUID workspaceId);
    List<DnsRecordJpaEntity> findAllByClusterId(UUID clusterId);
}
