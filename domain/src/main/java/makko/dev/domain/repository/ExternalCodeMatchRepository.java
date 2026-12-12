package makko.dev.domain.repository;

import makko.dev.domain.entity.ExternalCodeMatch;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Cang doc/ghi cho bang {@code external_code_matches}.
 */
public interface ExternalCodeMatchRepository {

    ExternalCodeMatch save(ExternalCodeMatch match);

    ExternalCodeMatch update(ExternalCodeMatch match);

    Optional<ExternalCodeMatch> findById(Long id);

    List<ExternalCodeMatch> findBySearchJobId(Long searchJobId);

    List<ExternalCodeMatch> findBySearchJobIdOrderBySimilarityScoreDesc(Long searchJobId);

    List<ExternalCodeMatch> findTopBySearchJobId(Long searchJobId, int limit);

    List<ExternalCodeMatch> findBySourceId(Long sourceId);

    List<ExternalCodeMatch> findBySimilarityScoreGreaterThan(BigDecimal minScore);

    long countBySearchJobId(Long searchJobId);

    void deleteById(Long id);

    void deleteBySearchJobId(Long searchJobId);
}
