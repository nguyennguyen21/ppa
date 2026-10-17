package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface CodeAdvancedMetricsJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.CodeAdvancedMetrics, Integer> {
    List<makko.dev.infrastructure.persistence.model.CodeAdvancedMetrics> findByCodeSnippet_CodeId(Integer id);

    @Query("SELECT m FROM makko.dev.infrastructure.persistence.model.CodeAdvancedMetrics m WHERE m.codeSnippet.codeId = :id ORDER BY m.createdAt DESC LIMIT 1")
    Optional<makko.dev.infrastructure.persistence.model.CodeAdvancedMetrics> findLatestByCodeSnippetId(@Param("id") Integer id);

    void deleteByCodeSnippet_CodeId(Integer id);
}