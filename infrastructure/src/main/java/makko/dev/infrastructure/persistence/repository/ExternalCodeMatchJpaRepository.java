package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface ExternalCodeMatchJpaRepository
        extends JpaRepository<makko.dev.infrastructure.persistence.model.ExternalCodeMatch, Long> {

    List<makko.dev.infrastructure.persistence.model.ExternalCodeMatch> findBySearchJob_Id(Long searchJobId);

    List<makko.dev.infrastructure.persistence.model.ExternalCodeMatch>
            findBySearchJob_IdOrderBySimilarityScoreDesc(Long searchJobId);

    List<makko.dev.infrastructure.persistence.model.ExternalCodeMatch>
            findBySearchJob_IdOrderBySimilarityScoreDesc(Long searchJobId, Pageable pageable);

    List<makko.dev.infrastructure.persistence.model.ExternalCodeMatch> findBySource_Id(Long sourceId);

    List<makko.dev.infrastructure.persistence.model.ExternalCodeMatch>
            findBySimilarityScoreGreaterThan(BigDecimal minScore);

    long countBySearchJob_Id(Long searchJobId);

    void deleteBySearchJob_Id(Long searchJobId);
}
