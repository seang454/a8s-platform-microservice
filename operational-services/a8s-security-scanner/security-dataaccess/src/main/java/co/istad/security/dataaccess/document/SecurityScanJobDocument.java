package co.istad.security.dataaccess.document;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Document(collection = "security_scan_jobs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityScanJobDocument {

    @Id
    private UUID id;
    private UUID projectId;
    private String containerImage;
    private String scannerType;
    private String status;
    private int criticalVulnerabilities;
    private int highVulnerabilities;
    private int mediumVulnerabilities;
    private int lowVulnerabilities;
    private Instant startedAt;
    private Instant finishedAt;
}
