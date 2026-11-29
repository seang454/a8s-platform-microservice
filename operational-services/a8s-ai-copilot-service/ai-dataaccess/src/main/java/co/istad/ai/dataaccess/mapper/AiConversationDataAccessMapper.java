package co.istad.ai.dataaccess.mapper;

import co.istad.ai.dataaccess.document.AiConversationDocument;
import co.istad.ai.domain.aggregate.AiConversationAggregate;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface AiConversationDataAccessMapper {
    AiConversationDocument toDocument(AiConversationAggregate aggregate);
    AiConversationAggregate toDomain(AiConversationDocument doc);
}
