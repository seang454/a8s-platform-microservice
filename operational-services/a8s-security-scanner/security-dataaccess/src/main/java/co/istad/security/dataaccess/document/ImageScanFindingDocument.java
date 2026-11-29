package co.istad.security.dataaccess.document;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Document(collection = "image_scan_findings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImageScanFindingDocument {

    @Id
    private UUID id;

    private UUID jobId;
    private String vulnerabilityId; // e.g. CVE-2023-1234
    private String pkgName;
    private String installedVersion;
    private String fixedVersion;
    private String severity; // CRITICAL, HIGH, MEDIUM, LOW
    private String title;
    private String description;
    private String primaryUrl;
    private Instant detectedAt;
}
