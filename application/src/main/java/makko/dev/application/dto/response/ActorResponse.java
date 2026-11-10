package makko.dev.application.dto.response;

import java.time.LocalDateTime;

public record ActorResponse(
        Integer actorId,
        String actorCode,
        String actorType,
        String description,
        Boolean isActive,
        Integer codeId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
