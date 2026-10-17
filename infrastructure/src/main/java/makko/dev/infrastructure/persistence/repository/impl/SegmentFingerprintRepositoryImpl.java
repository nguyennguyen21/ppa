package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.SegmentFingerprint;
import makko.dev.domain.repository.SegmentFingerprintRepository;
import makko.dev.infrastructure.persistence.mapper.SegmentFingerprintMapper;
import makko.dev.infrastructure.persistence.repository.SegmentFingerprintJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class SegmentFingerprintRepositoryImpl implements SegmentFingerprintRepository {
    private final SegmentFingerprintJpaRepository jpa;
    private final SegmentFingerprintMapper mapper;

    public SegmentFingerprintRepositoryImpl(SegmentFingerprintJpaRepository jpa, SegmentFingerprintMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<SegmentFingerprint> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<SegmentFingerprint> findByFingerprint(String fp) { return mapper.toDomainList(jpa.findByFingerprint(fp)); }
    @Override public List<SegmentFingerprint> findByIsVerified(Boolean v) { return mapper.toDomainList(jpa.findByIsVerified(v)); }
    @Override public SegmentFingerprint save(SegmentFingerprint d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public List<SegmentFingerprint> saveAll(List<SegmentFingerprint> list) { return mapper.toDomainList(jpa.saveAll(mapper.toEntityList(list))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
}