package co.istad.ai.dataaccess.document;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Document(collection = "ai_conversations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiConversationDocument {

    @Id
    private UUID id;
    private UUID userUuid;
    private UUID workspaceId;
    private String title;
    private String modelName;
    private Instant createdAt;
    private Instant updatedAt;
}
