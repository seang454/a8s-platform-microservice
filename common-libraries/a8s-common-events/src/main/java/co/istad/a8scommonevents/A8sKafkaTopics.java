package co.istad.a8scommonevents;

/**
 * Standard centralized Kafka topic constants across all Antigravity microservices.
 */
public final class A8sKafkaTopics {

    private A8sKafkaTopics() {
    }

    public static final String WORKSPACE_EVENTS = "a8s.workspace.events";
    public static final String CLUSTER_EVENTS = "a8s.cluster.events";
    public static final String DBAAS_EVENTS = "a8s.dbaas.events";
    public static final String ORCHESTRATOR_EVENTS = "a8s.orchestrator.events";
    public static final String GIT_EVENTS = "a8s.git.events";
    public static final String BILLING_EVENTS = "a8s.billing.events";
    public static final String BACKUP_EVENTS = "a8s.backup.events";
    public static final String NOTIFICATION_EVENTS = "a8s.notification.events";
    public static final String SECURITY_EVENTS = "a8s.security.events";
    public static final String MONITORING_EVENTS = "a8s.monitoring.events";
    public static final String AUDIT_EVENTS = "a8s.audit.events";
    public static final String AI_EVENTS = "a8s.ai.events";
    public static final String DNS_EVENTS = "a8s.dns.events";
    public static final String SECRET_EVENTS = "a8s.secret.events";
    public static final String TERMINAL_EVENTS = "a8s.terminal.events";
}
