package makko.dev.domain.repository;

import makko.dev.domain.entity.StscIlcsResult;
import makko.dev.domain.enums.AlgorithmUsed;
import java.util.List;
import java.util.Optional;

public interface StscIlcsResultRepository {
    Optional<StscIlcsResult> findById(Integer stscIlcsId);
    List<StscIlcsResult> findByFirstSnippetId(Integer firstId);
    List<StscIlcsResult> findBySecondSnippetId(Integer secondId);
    List<StscIlcsResult> findBySnippetPair(Integer firstId, Integer secondId);
    Optional<StscIlcsResult> findBySnippetPairAndAlgorithm(Integer firstId, Integer secondId, AlgorithmUsed algorithm);
    StscIlcsResult save(StscIlcsResult result);
    void deleteById(Integer stscIlcsId);
    void deleteBySnippetId(Integer snippetId);
}