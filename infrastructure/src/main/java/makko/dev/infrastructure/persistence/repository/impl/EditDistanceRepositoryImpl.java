package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.EditDistance;
import makko.dev.domain.enums.EditMatchType;
import makko.dev.domain.repository.EditDistanceRepository;
import makko.dev.infrastructure.persistence.mapper.EditDistanceMapper;
import makko.dev.infrastructure.persistence.repository.EditDistanceJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class EditDistanceRepositoryImpl implements EditDistanceRepository {

    private final EditDistanceJpaRepository jpa;
    private final EditDistanceMapper mapper;

    public EditDistanceRepositoryImpl(EditDistanceJpaRepository jpa, EditDistanceMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<EditDistance> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public EditDistance save(EditDistance d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    @Transactional
    public void deleteBySnippetId(Integer snippetId) {
        if (snippetId == null) {
            return;
        }
        List<makko.dev.infrastructure.persistence.model.EditDistance> toDelete = new ArrayList<>();
        toDelete.addAll(jpa.findByFirstSnippet_CodeId(snippetId));
        toDelete.addAll(jpa.findBySecondSnippet_CodeId(snippetId));

        if (!toDelete.isEmpty()) {
            jpa.deleteAll(toDelete);
        }
    }

    @Override
    public List<EditDistance> findByFirstSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findByFirstSnippet_CodeId(id));
    }

    @Override
    public List<EditDistance> findBySecondSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findBySecondSnippet_CodeId(id));
    }

    @Override
    public List<EditDistance> findByMatchType(EditMatchType t) {
        return mapper.toDomainList(jpa.findByMatchType(t));
    }

    @Override
    public Optional<EditDistance> findBySnippetPair(Integer f, Integer s) {
        return jpa.findBySnippetPair(f, s).map(mapper::toDomain);
    }
}