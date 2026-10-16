package makko.dev.domain.repository;

import makko.dev.domain.entity.KgramIndex;
import java.util.List;
import java.util.Optional;

public interface KgramIndexRepository {
    Optional<KgramIndex> findById(Integer kgramId);
    List<KgramIndex> findByCodeSnippetId(Integer codeSnippetId);
    List<KgramIndex> findByKgramHash(String hash);
    List<KgramIndex> findByKgramHashAndSize(String hash, Integer size);
    List<KgramIndex> findByKgramSize(Integer size);
    KgramIndex save(KgramIndex kgram);
    List<KgramIndex> saveAll(List<KgramIndex> kgrams);
    void deleteById(Integer kgramId);
    void deleteByCodeSnippetId(Integer codeSnippetId);
    long countByCodeSnippetId(Integer codeSnippetId);
    long countByKgramHash(String hash);
}