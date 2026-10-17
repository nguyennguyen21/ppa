package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface NgramDataJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.NgramData, Integer> {
    List<makko.dev.infrastructure.persistence.model.NgramData> findByCodeSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.NgramData> findByNgramSize(Integer size);
    List<makko.dev.infrastructure.persistence.model.NgramData> findByCodeSnippet_CodeIdAndNgramSize(Integer id, Integer size);
    List<makko.dev.infrastructure.persistence.model.NgramData> findByNgramHash(String hash);
    void deleteByCodeSnippet_CodeId(Integer id);
    long countByCodeSnippet_CodeId(Integer id);
}