package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.domain.enums.TokenType;
import makko.dev.domain.repository.CodeSnippetTokenRepository;
import makko.dev.infrastructure.persistence.mapper.CodeSnippetTokenMapper;
import makko.dev.infrastructure.persistence.repository.CodeSnippetTokenJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class CodeSnippetTokenRepositoryImpl implements CodeSnippetTokenRepository {
    private final CodeSnippetTokenJpaRepository jpa;
    private final CodeSnippetTokenMapper mapper;

    public CodeSnippetTokenRepositoryImpl(CodeSnippetTokenJpaRepository jpa, CodeSnippetTokenMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<CodeSnippetToken> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<CodeSnippetToken> findByCodeSnippetId(Integer id) { return mapper.toDomainList(jpa.findByCodeSnippet_CodeId(id)); }
    @Override public List<CodeSnippetToken> findByCodeSnippetIdOrderByPosition(Integer id) { return mapper.toDomainList(jpa.findByCodeSnippet_CodeIdOrderByTokenPosition(id)); }
    @Override public List<CodeSnippetToken> findByCodeSnippetIdAndType(Integer id, TokenType t) { return mapper.toDomainList(jpa.findByCodeSnippet_CodeIdAndTokenType(id, t)); }
    @Override public List<CodeSnippetToken> findByCodeSnippetIdAndData(Integer id, String data) { return mapper.toDomainList(jpa.findByCodeSnippet_CodeIdAndTokenData(id, data)); }
    @Override public CodeSnippetToken save(CodeSnippetToken d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public List<CodeSnippetToken> saveAll(List<CodeSnippetToken> list) { return mapper.toDomainList(jpa.saveAll(mapper.toEntityList(list))); }
    @Override @Transactional public void deleteByCodeSnippetId(Integer id) { jpa.deleteByCodeSnippet_CodeId(id); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override public long countByCodeSnippetId(Integer id) { return jpa.countByCodeSnippet_CodeId(id); }
    @Override public long countDistinctDataByCodeSnippetId(Integer id) { return jpa.countDistinctDataByCodeSnippetId(id); }
    @Override public double averageLengthByCodeSnippetIdAndType(Integer id, TokenType t) {
        Double v = jpa.averageLengthByCodeSnippetIdAndType(id, t);
        return v == null ? 0 : v;
    }

    @Override
    public Integer findMaxTokenVersionByCodeSnippetId(Integer codeSnippetId) {
        Integer maxVersion =
                jpa.findMaxTokenVersionByCodeSnippetId(codeSnippetId);

        return maxVersion != null ? maxVersion : 0;
    }
}