package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.FingerprintIndex;
import makko.dev.domain.repository.FingerprintIndexRepository;
import makko.dev.infrastructure.persistence.mapper.FingerprintIndexMapper;
import makko.dev.infrastructure.persistence.repository.FingerprintIndexJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class FingerprintIndexRepositoryImpl implements FingerprintIndexRepository {
    private final FingerprintIndexJpaRepository jpa;
    private final FingerprintIndexMapper mapper;

    public FingerprintIndexRepositoryImpl(FingerprintIndexJpaRepository jpa, FingerprintIndexMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<FingerprintIndex> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public Optional<FingerprintIndex> findByFingerprintHash(String h) { return jpa.findByFingerprintHash(h).map(mapper::toDomain); }
    @Override public List<FingerprintIndex> findAll() { return mapper.toDomainList(jpa.findAll()); }
    @Override public List<FingerprintIndex> findByIsBaseFile(Boolean v) { return mapper.toDomainList(jpa.findByIsBaseFile(v)); }
    @Override public FingerprintIndex save(FingerprintIndex d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public List<FingerprintIndex> saveAll(List<FingerprintIndex> list) { return mapper.toDomainList(jpa.saveAll(mapper.toEntityList(list))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override public long count() { return jpa.count(); }
    @Override public boolean existsByFingerprintHash(String h) { return jpa.existsByFingerprintHash(h); }
}