package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.LanguageProfile;
import makko.dev.domain.repository.LanguageProfileRepository;
import makko.dev.infrastructure.persistence.mapper.LanguageProfileMapper;
import makko.dev.infrastructure.persistence.repository.LanguageProfileJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public class LanguageProfileRepositoryImpl implements LanguageProfileRepository {

    private final LanguageProfileJpaRepository jpaRepository;
    private final LanguageProfileMapper mapper;

    public LanguageProfileRepositoryImpl(LanguageProfileJpaRepository jpaRepository, LanguageProfileMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LanguageProfile> findByLanguageCode(String languageCode) {
        return jpaRepository.findByLanguageCode(languageCode).map(mapper::toDomain);
    }

    @Override
    @Transactional
    public LanguageProfile save(LanguageProfile profile) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(profile)));
    }
}