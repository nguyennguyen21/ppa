package makko.dev.application.service.actor;

import makko.dev.application.dto.response.ActorResponse;
import makko.dev.domain.entity.Actor;
import makko.dev.domain.repository.ActorRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ActorService {

    private final ActorRepository actorRepository;

    public ActorService(ActorRepository actorRepository) {
        this.actorRepository = actorRepository;
    }

    public java.util.Optional<ActorResponse> getById(Integer id) {
        return actorRepository.findByIdWithCodeSnippet(id).map(this::toResponse);
    }

    public List<ActorResponse> getAll() {
        return actorRepository.findAll().stream().map(this::toResponse).collect(Collectors.toList());
    }

    private ActorResponse toResponse(Actor a) {
        Integer codeId = (a.getCodeSnippet() == null) ? null : a.getCodeSnippet().getCodeId();
        return new ActorResponse(
                a.getActorId(),
                a.getActorCode(),
                a.getActorType() == null ? null : a.getActorType().name(),
                a.getDescription(),
                a.getIsActive(),
                codeId,
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }
}
