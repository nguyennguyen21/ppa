package makko.dev.domain.repository;

import makko.dev.domain.entity.EditDistance;
import makko.dev.domain.enums.EditMatchType;
import java.util.List;
import java.util.Optional;

public interface EditDistanceRepository {
    Optional<EditDistance> findById(Integer distanceId);
    Optional<EditDistance> findBySnippetPair(Integer firstId, Integer secondId);
    List<EditDistance> findByFirstSnippetId(Integer firstId);
    List<EditDistance> findBySecondSnippetId(Integer secondId);
    List<EditDistance> findByMatchType(EditMatchType matchType);
    EditDistance save(EditDistance distance);
    void deleteById(Integer distanceId);
    void deleteBySnippetId(Integer snippetId);
}