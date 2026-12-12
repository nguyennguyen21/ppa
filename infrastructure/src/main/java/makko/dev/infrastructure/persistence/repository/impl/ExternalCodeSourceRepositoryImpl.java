package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.ExternalCodeSource;
import makko.dev.domain.repository.ExternalCodeSourceRepository;
import makko.dev.infrastructure.persistence.mapper.ExternalCodeSourceMapper;
import makko.dev.infrastructure.persistence.repository.ExternalCodeSourceJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ExternalCodeSourceRepositoryImpl implements ExternalCodeSourceRepository {

    private final ExternalCodeSourceJpaRepository jpa;
    private final ExternalCodeSourceMapper mapper;

    public ExternalCodeSourceRepositoryImpl(ExternalCodeSourceJpaRepository jpa,
                                            ExternalCodeSourceMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public ExternalCodeSource save(ExternalCodeSource source) { return mapper.toDomain(jpa.save(mapper.toEntity(source))); }
    @Override public ExternalCodeSource update(ExternalCodeSource source) { return mapper.toDomain(jpa.save(mapper.toEntity(source))); }
    @Override public Optional<ExternalCodeSource> findById(Long id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public Optional<ExternalCodeSource> findByProviderAndExternalId(String provider, String externalId) { return jpa.findByProviderAndExternalId(provider, externalId).map(mapper::toDomain); }
    @Override public List<ExternalCodeSource> findByProvider(String provider) { return mapper.toDomainList(jpa.findByProvider(provider)); }
    @Override public List<ExternalCodeSource> findByContentHash(String contentHash) { return mapper.toDomainList(jpa.findByContentHash(contentHash)); }
    @Override public List<ExternalCodeSource> findByLanguage(String language) { return mapper.toDomainList(jpa.findByLanguage(language)); }
    @Override public List<ExternalCodeSource> findRecent(int limit) { return mapper.toDomainList(jpa.findAllByOrderByCreatedAtDesc(PageRequest.of(0, limit)).getContent()); }
    @Override public long count() { return jpa.count(); }
    @Override public void deleteById(Long id) { jpa.deleteById(id); }
}
