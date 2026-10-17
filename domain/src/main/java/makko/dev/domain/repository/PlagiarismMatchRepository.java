package makko.dev.domain.repository;

import makko.dev.domain.entity.PlagiarismMatch;
import makko.dev.domain.enums.Severity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface PlagiarismMatchRepository {
    Optional<PlagiarismMatch> findById(Integer plagiarismMatchesId);
    Optional<PlagiarismMatch> findBySnippetPair(Integer firstId, Integer secondId);
    List<PlagiarismMatch> findByFirstSnippetId(Integer firstId);
    List<PlagiarismMatch> findBySecondSnippetId(Integer secondId);
    List<PlagiarismMatch> findBySeverity(Severity severity);
    List<PlagiarismMatch> findByIsReviewed(Boolean isReviewed);
    List<PlagiarismMatch> findBySimilarityPercentageGreaterThan(BigDecimal minPercentage);
    List<PlagiarismMatch> findSuspicious(BigDecimal threshold);
    List<PlagiarismMatch> findByReviewedById(Integer reviewerId);
    PlagiarismMatch save(PlagiarismMatch match);
    PlagiarismMatch update(PlagiarismMatch match);
    void deleteById(Integer plagiarismMatchesId);
    void deleteBySnippetId(Integer snippetId);
    long count();
    long countBySeverity(Severity severity);
    long countByIsReviewed(Boolean isReviewed);
}