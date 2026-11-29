package co.istad.a8scommonevents;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * Standard CloudEvents-compliant event envelope for all Antigravity (a8s) asynchronous messaging.
 *
 * @param <T> Event payload type
 */
public class A8sEvent<T> implements Serializable {

    private String eventId;
    private String eventType;
    private UUID aggregateId;
    private Instant timestamp;
    private int version;
    private T payload;

    public A8sEvent() {
    }

    public A8sEvent(String eventType, UUID aggregateId, T payload) {
        this.eventId = UUID.randomUUID().toString();
        this.eventType = eventType;
        this.aggregateId = aggregateId;
        this.timestamp = Instant.now();
        this.version = 1;
        this.payload = payload;
    }

    public A8sEvent(String eventId, String eventType, UUID aggregateId, Instant timestamp, int version, T payload) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.aggregateId = aggregateId;
        this.timestamp = timestamp;
        this.version = version;
        this.payload = payload;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public void setAggregateId(UUID aggregateId) {
        this.aggregateId = aggregateId;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public T getPayload() {
        return payload;
    }

    public void setPayload(T payload) {
        this.payload = payload;
    }

    @Override
    public String toString() {
        return "A8sEvent{" +
                "eventId='" + eventId + '\'' +
                ", eventType='" + eventType + '\'' +
                ", aggregateId=" + aggregateId +
                ", timestamp=" + timestamp +
                ", version=" + version +
                ", payload=" + payload +
                '}';
    }
}
