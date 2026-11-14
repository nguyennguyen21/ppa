package makko.dev.domain.repository;

import makko.dev.domain.entity.CodeOriginClassification;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface CodeOriginClassificationRepository {
    Optional<CodeOriginClassification> findById(Integer classificationId);
    List<CodeOriginClassification> findByCodeSnippetId(Integer codeSnippetId);
    Optional<CodeOriginClassification> findLatestByCodeSnippetId(Integer codeSnippetId);
    List<CodeOriginClassification> findByPredictedOrigin(String origin);
    List<CodeOriginClassification> findByConfidenceGreaterThan(BigDecimal minConfidence);
    List<CodeOriginClassification> findByModelUsed(String modelName);
    CodeOriginClassification save(CodeOriginClassification classification);
    void deleteById(Integer classificationId);
    void deleteByCodeSnippetId(Integer codeSnippetId);
    void deleteByCodeSnippetIdAndModelVersion(Integer codeSnippetId, String modelVersion);

    /** Thong ke nhanh so luong theo nhan du doan (human/ai/trung gian). */
    List<Object[]> countGroupedByPredictedOrigin();
}
