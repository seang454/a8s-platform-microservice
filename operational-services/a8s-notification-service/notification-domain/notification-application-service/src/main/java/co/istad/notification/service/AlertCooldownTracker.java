package co.istad.notification.service;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deduplicates repeated cluster alerts within a configurable cooldown window
 * and tracks active firing alerts so recovery ("RESOLVED") emails are only
 * dispatched when a previously firing alert clears.
 */
@Component
public class AlertCooldownTracker {

    private final ConcurrentHashMap<String, Instant> activeAlerts = new ConcurrentHashMap<>();

    public boolean shouldFireAndRecord(UUID clusterId, String alertKey, int cooldownMinutes) {
        if (clusterId == null || alertKey == null || alertKey.isBlank()) {
            return true;
        }
        String compositeKey = key(clusterId, alertKey);
        Instant now = Instant.now();
        int safeCooldown = Math.max(1, cooldownMinutes);

        Instant previous = activeAlerts.get(compositeKey);
        if (previous != null && Duration.between(previous, now).toMinutes() < safeCooldown) {
            return false;
        }
        activeAlerts.put(compositeKey, now);
        return true;
    }

    public boolean markResolvedAndWasActive(UUID clusterId, String alertKey) {
        if (clusterId == null || alertKey == null || alertKey.isBlank()) {
            return false;
        }
        return activeAlerts.remove(key(clusterId, alertKey)) != null;
    }

    public boolean isActive(UUID clusterId, String alertKey) {
        if (clusterId == null || alertKey == null || alertKey.isBlank()) {
            return false;
        }
        return activeAlerts.containsKey(key(clusterId, alertKey));
    }

    private String key(UUID clusterId, String alertKey) {
        return clusterId + "::" + alertKey.trim().toUpperCase();
    }
}
