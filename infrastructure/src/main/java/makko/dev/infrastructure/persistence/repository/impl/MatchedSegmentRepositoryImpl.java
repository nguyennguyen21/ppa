package makko.dev.infrastructure.persistence.repository.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import makko.dev.domain.entity.MatchedSegment;
import makko.dev.domain.enums.MatchType;
import makko.dev.domain.repository.MatchedSegmentRepository;
import makko.dev.infrastructure.persistence.mapper.MatchedSegmentMapper;
import makko.dev.infrastructure.persistence.repository.MatchedSegmentJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Repository
public class MatchedSegmentRepositoryImpl implements MatchedSegmentRepository {
    private final MatchedSegmentJpaRepository jpa;
    private final MatchedSegmentMapper mapper;

    @PersistenceContext
    private EntityManager entityManager;

    public MatchedSegmentRepositoryImpl(MatchedSegmentJpaRepository jpa, MatchedSegmentMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<MatchedSegment> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<MatchedSegment> findByFirstSnippetId(Integer id) { return mapper.toDomainList(jpa.findByFirstSnippet_CodeId(id)); }
    @Override public List<MatchedSegment> findBySecondSnippetId(Integer id) { return mapper.toDomainList(jpa.findBySecondSnippet_CodeId(id)); }
    @Override public List<MatchedSegment> findBySnippetPair(Integer f, Integer s) { return mapper.toDomainList(jpa.findBySnippetPair(f, s)); }
    @Override public List<MatchedSegment> findByMatchType(MatchType t) { return mapper.toDomainList(jpa.findByMatchType(t)); }
    @Override public List<MatchedSegment> findBySimilarityScoreGreaterThan(BigDecimal m) { return mapper.toDomainList(jpa.findBySimilarityScoreGreaterThan(m)); }
    @Override public List<MatchedSegment> findByIsConfirmed(Boolean c) { return mapper.toDomainList(jpa.findByIsConfirmed(c)); }
    @Override public List<MatchedSegment> findByConfirmedById(Integer id) { return mapper.toDomainList(jpa.findByConfirmedBy_ActorId(id)); }
    @Override public MatchedSegment save(MatchedSegment d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public MatchedSegment update(MatchedSegment d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public List<MatchedSegment> saveAll(List<MatchedSegment> d) {
        List<makko.dev.infrastructure.persistence.model.MatchedSegment> entities = mapper.toEntityList(d);
        List<makko.dev.infrastructure.persistence.model.MatchedSegment> saved = jpa.saveAll(entities);
        return mapper.toDomainList(saved);
    }

    @Override
    public List<MatchedSegment> findAll() {
        // ✅ TỐI ƯU: Dùng JOIN FETCH để tải sẵn FirstSnippet và SecondSnippet
        // Giúp tránh N+1 Query Problem khi UseCase gọi seg.getFirstSnippet()

        // ✅ THÊM: Sử dụng tên đầy đủ của JPA Entity để tránh lỗi "Not an entity"
        // (vì import MatchedSegment ở đầu file đang trỏ về lớp Domain)
        String jpql = "SELECT m FROM makko.dev.infrastructure.persistence.model.MatchedSegment m " +
                "JOIN FETCH m.firstSnippet " +
                "JOIN FETCH m.secondSnippet";

        // ✅ THÊM: Lấy danh sách JPA Entity từ database
        List<makko.dev.infrastructure.persistence.model.MatchedSegment> jpaList = entityManager
                .createQuery(jpql, makko.dev.infrastructure.persistence.model.MatchedSegment.class)
                .getResultList();

        // ✅ THÊM: Map danh sách JPA Entity sang Domain Entity trước khi trả về
        return mapper.toDomainList(jpaList);
    }




    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteBySnippetId(Integer id) { jpa.deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(id, id); }
}