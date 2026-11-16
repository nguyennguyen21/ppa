package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class KgramIndexMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public KgramIndexMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.KgramIndex toDomain(makko.dev.infrastructure.persistence.model.KgramIndex jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.KgramIndex d = new makko.dev.domain.entity.KgramIndex();
        d.setKgramId(jpa.getKgramId());
        if (jpa.getCodeSnippet() != null) {
            try {
                d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
            } catch (org.hibernate.LazyInitializationException ignored) {
                // detached: chi giu id neu co the
                makko.dev.domain.entity.CodeSnippet stub = new makko.dev.domain.entity.CodeSnippet();
                try {
                    stub.setCodeId(jpa.getCodeSnippet().getCodeId());
                } catch (org.hibernate.LazyInitializationException ignored2) {
                    // bo qua
                }
                d.setCodeSnippet(stub);
            }
        }
        d.setKgramHash(jpa.getKgramHash());
        // kgram_value / kgram_size live in the normalized `kgram` dictionary (3NF)
        if (jpa.getKgram() != null) {
            d.setKgramValue(jpa.getKgram().getKgramValue());
            d.setKgramSize(jpa.getKgram().getKgramSize());
        }
        d.setPositions(jpa.getPositions());
        d.setTokenSequence(jpa.getTokenSequence());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.KgramIndex toEntity(makko.dev.domain.entity.KgramIndex d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.KgramIndex jpa = new makko.dev.infrastructure.persistence.model.KgramIndex();
        jpa.setKgramId(d.getKgramId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setKgramHash(d.getKgramHash());
        jpa.setPositions(d.getPositions());
        jpa.setTokenSequence(d.getTokenSequence());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.KgramIndex> toDomainList(List<makko.dev.infrastructure.persistence.model.KgramIndex> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.KgramIndex> toEntityList(List<makko.dev.domain.entity.KgramIndex> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}
