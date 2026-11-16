package makko.dev.domain.repository;

import makko.dev.domain.entity.MatchedSegment;
import makko.dev.domain.enums.MatchType;



import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public interface MatchedSegmentRepository {
    Optional<MatchedSegment> findById(Integer segmentId);
    List<MatchedSegment> findByFirstSnippetId(Integer firstId);
    List<MatchedSegment> findBySecondSnippetId(Integer secondId);
    List<MatchedSegment> findBySnippetPair(Integer firstId, Integer secondId);
    List<MatchedSegment> findByMatchType(MatchType matchType);
    List<MatchedSegment> findBySimilarityScoreGreaterThan(BigDecimal minScore);
    List<MatchedSegment> findByIsConfirmed(Boolean isConfirmed);
    List<MatchedSegment> findByConfirmedById(Integer confirmedById);
    MatchedSegment save(MatchedSegment segment);
    MatchedSegment update(MatchedSegment segment);
    List<MatchedSegment> saveAll(List<MatchedSegment> segments);
    List<MatchedSegment> findAll();



    void deleteById(Integer segmentId);
    void deleteBySnippetId(Integer snippetId);
}