package co.istad.workspace.dataaccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "environment_variables")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentVariableJpaEntity {

    @Id
    private UUID id;

    @Column(name = "environment_id", nullable = false)
    private UUID environmentId;

    @Column(name = "key_name", nullable = false, length = 120)
    private String key;

    @Column(columnDefinition = "text")
    private String value;

    @Column(name = "is_vault_secret")
    private boolean isVaultSecret;
}
