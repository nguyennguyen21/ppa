package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CodeSnippetArchiveJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.CodeSnippetArchive, Integer> {
    List<makko.dev.infrastructure.persistence.model.CodeSnippetArchive> findByLanguage(String l);
    List<makko.dev.infrastructure.persistence.model.CodeSnippetArchive> findByAssignmentId(String a);

    @Query("SELECT a FROM makko.dev.infrastructure.persistence.model.CodeSnippetArchive a WHERE a.archivedAt BETWEEN :s AND :e")
    List<makko.dev.infrastructure.persistence.model.CodeSnippetArchive> findByArchivedBetween(@Param("s") LocalDateTime s, @Param("e") LocalDateTime e);
}