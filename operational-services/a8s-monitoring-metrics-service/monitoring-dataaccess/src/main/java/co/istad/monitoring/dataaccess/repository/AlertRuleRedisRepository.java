package co.istad.monitoring.dataaccess.repository;

import co.istad.monitoring.dataaccess.entity.AlertRuleRedisHash;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AlertRuleRedisRepository extends CrudRepository<AlertRuleRedisHash, String> {
    List<AlertRuleRedisHash> findAllByWorkspaceId(String workspaceId);
    List<AlertRuleRedisHash> findAllByClusterId(String clusterId);
}
