package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.CodeOriginClassification;
import makko.dev.domain.repository.CodeOriginClassificationRepository;
import makko.dev.infrastructure.persistence.mapper.CodeOriginClassificationMapper;
import makko.dev.infrastructure.persistence.repository.CodeOriginClassificationJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class CodeOriginClassificationRepositoryImpl implements CodeOriginClassificationRepository {
    private final CodeOriginClassificationJpaRepository jpa;
    private final CodeOriginClassificationMapper mapper;

    public CodeOriginClassificationRepositoryImpl(CodeOriginClassificationJpaRepository jpa, CodeOriginClassificationMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<CodeOriginClassification> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }

    /**
     * Danh sach lich su, sap xep moi nhat truoc. Nho vay {@code get(0)} luon la
     * ban ghi moi nhat, khong phu thuoc vao thu tu vat ly cua DB.
     */
    @Override public List<CodeOriginClassification> findByCodeSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findAllBySnippetOrdered(id));
    }

    @Override public Optional<CodeOriginClassification> findLatestByCodeSnippetId(Integer id) {
        return jpa.findFirstByCodeSnippet_CodeIdOrderByCreatedAtDescClassificationIdDesc(id).map(mapper::toDomain);
    }

    @Override public List<CodeOriginClassification> findByPredictedOrigin(String o) { return mapper.toDomainList(jpa.findByPredictedOrigin(o)); }
    @Override public List<CodeOriginClassification> findByConfidenceGreaterThan(BigDecimal m) { return mapper.toDomainList(jpa.findByConfidenceScoreGreaterThan(m)); }
    @Override public List<CodeOriginClassification> findByModelUsed(String m) { return mapper.toDomainList(jpa.findByModelUsed(m)); }
    @Override public CodeOriginClassification save(CodeOriginClassification d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }

    @Override @Transactional
    public void deleteByCodeSnippetId(Integer id) { jpa.deleteByCodeSnippet_CodeId(id); }

    @Override @Transactional
    public void deleteByCodeSnippetIdAndModelVersion(Integer id, String modelVersion) {
        jpa.deleteByCodeSnippet_CodeIdAndModelVersion(id, modelVersion);
    }

    @Override public List<Object[]> countGroupedByPredictedOrigin() { return jpa.countGroupedByPredictedOrigin(); }
}
