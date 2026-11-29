package co.istad.monitoring.dataaccess.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.redis.core.index.Indexed;

import java.io.Serializable;
import java.time.Instant;

@RedisHash("alert_rules")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertRuleRedisHash implements Serializable {

    @Id
    private String id;

    @Indexed
    private String clusterId;

    @Indexed
    private String workspaceId;

    private String ruleName;
    private String metricName;
    private String comparisonOperator;
    private double threshold;
    private int durationMinutes;
    private String severity;
    private boolean enabled;
    private Instant createdAt;
}
