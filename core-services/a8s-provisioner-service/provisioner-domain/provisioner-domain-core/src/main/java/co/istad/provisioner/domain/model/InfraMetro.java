package co.istad.provisioner.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfraMetro {
    private UUID id;
    private String code;
    private String displayName;
    private String countryCode;
    private Instant createdAt;
}
