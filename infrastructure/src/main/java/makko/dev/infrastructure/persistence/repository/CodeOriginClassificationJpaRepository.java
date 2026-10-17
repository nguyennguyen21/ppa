package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface CodeOriginClassificationJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.CodeOriginClassification, Integer> {
    List<makko.dev.infrastructure.persistence.model.CodeOriginClassification> findByCodeSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.CodeOriginClassification> findByPredictedOrigin(String origin);
    List<makko.dev.infrastructure.persistence.model.CodeOriginClassification> findByConfidenceScoreGreaterThan(BigDecimal min);
    List<makko.dev.infrastructure.persistence.model.CodeOriginClassification> findByModelUsed(String model);

    @Query("SELECT c FROM makko.dev.infrastructure.persistence.model.CodeOriginClassification c WHERE c.codeSnippet.codeId = :id ORDER BY c.createdAt DESC LIMIT 1")
    Optional<makko.dev.infrastructure.persistence.model.CodeOriginClassification> findLatestByCodeSnippetId(@Param("id") Integer id);

    void deleteByCodeSnippet_CodeId(Integer id);
}
