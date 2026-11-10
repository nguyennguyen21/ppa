package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface KgramIndexJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.KgramIndex, Integer> {
    List<makko.dev.infrastructure.persistence.model.KgramIndex> findByCodeSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.KgramIndex> findByKgramHash(String hash);
    List<makko.dev.infrastructure.persistence.model.KgramIndex> findByKgramHashAndKgram_KgramSize(String hash, Integer size);
    List<makko.dev.infrastructure.persistence.model.KgramIndex> findByKgram_KgramSize(Integer size);
    void deleteByCodeSnippet_CodeId(Integer id);
    long countByCodeSnippet_CodeId(Integer id);
    long countByKgramHash(String hash);
}
