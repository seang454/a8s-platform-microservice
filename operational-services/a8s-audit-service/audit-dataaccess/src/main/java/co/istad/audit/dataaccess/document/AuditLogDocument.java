package co.istad.audit.dataaccess.document;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Document(collection = "audit_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLogDocument {

    @Id
    private UUID id;
    private UUID userUuid;
    private String userEmail;
    private UUID workspaceId;
    private String action;
    private String resourceType;
    private String resourceId;
    private String clientIp;
    private String userAgent;
    private String detailsJson;
    private boolean success;
    private Instant timestamp;
}
