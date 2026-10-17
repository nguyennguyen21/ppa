package makko.dev.domain.repository;

import makko.dev.domain.entity.NgramData;
import java.util.List;
import java.util.Optional;

public interface NgramDataRepository {
    Optional<NgramData> findById(Integer ngramId);
    List<NgramData> findByCodeSnippetId(Integer codeSnippetId);
    List<NgramData> findByNgramSize(Integer size);
    List<NgramData> findByCodeSnippetIdAndSize(Integer codeSnippetId, Integer size);
    List<NgramData> findByNgramHash(String hash);
    NgramData save(NgramData ngram);
    List<NgramData> saveAll(List<NgramData> ngrams);
    void deleteById(Integer ngramId);
    void deleteByCodeSnippetId(Integer codeSnippetId);
    long countByCodeSnippetId(Integer codeSnippetId);
}