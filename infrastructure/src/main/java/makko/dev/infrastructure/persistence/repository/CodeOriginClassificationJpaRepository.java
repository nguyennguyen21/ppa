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

    /**
     * Ban ghi moi nhat cua mot snippet.
     *
     * <p>Query cu dung {@code LIMIT 1} trong JPQL, khong phai moi ban Hibernate
     * deu ho tro. Derived query duoi day tuong thich rong hon va sap xep ca
     * {@code classification_id} de tranh truong hop nhieu ban ghi cung
     * {@code created_at} (do do chinh xac chi den giay).</p>
     */
    Optional<makko.dev.infrastructure.persistence.model.CodeOriginClassification>
            findFirstByCodeSnippet_CodeIdOrderByCreatedAtDescClassificationIdDesc(Integer id);

    @Query("SELECT c FROM makko.dev.infrastructure.persistence.model.CodeOriginClassification c "
            + "WHERE c.codeSnippet.codeId = :id ORDER BY c.createdAt DESC, c.classificationId DESC")
    List<makko.dev.infrastructure.persistence.model.CodeOriginClassification> findAllBySnippetOrdered(@Param("id") Integer id);

    void deleteByCodeSnippet_CodeId(Integer id);

    void deleteByCodeSnippet_CodeIdAndModelVersion(Integer id, String modelVersion);

    long countByPredictedOrigin(String predictedOrigin);

    @Query("SELECT c.predictedOrigin, COUNT(c) FROM makko.dev.infrastructure.persistence.model.CodeOriginClassification c "
            + "GROUP BY c.predictedOrigin")
    List<Object[]> countGroupedByPredictedOrigin();
}
