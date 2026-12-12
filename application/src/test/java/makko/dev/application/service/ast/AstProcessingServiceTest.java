package makko.dev.application.service.ast;

import makko.dev.application.dto.result.ParseResult;
import makko.dev.domain.entity.AstAnalysis;
import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.repository.AstAnalysisRepository;
import makko.dev.domain.repository.AstNodeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AstProcessingServiceTest {

    @Test
    @DisplayName("AST sau bi cat tai gioi han do sau de tranh de quy vo han")
    void truncateDeepAst() {
        AstAnalysisRepository analysisRepo = mock(AstAnalysisRepository.class);
        AstNodeRepository nodeRepo = mock(AstNodeRepository.class);
        AstParserService parserService = mock(AstParserService.class);

        AstProcessingService service = new AstProcessingService(analysisRepo, nodeRepo);
        service.setAstParserService(parserService);

        CodeSnippet snippet = new CodeSnippet();
        snippet.setCodeId(7);
        snippet.setNormalizedContent("int main(){}");
        snippet.setLanguage("c");

        AstNode root = deepChain(700);
        when(parserService.parse(any(), any())).thenReturn(new ParseResult(root, List.of(), "test-parser", 1L));
        when(analysisRepo.findByCodeSnippetId(7)).thenReturn(List.of());
        when(analysisRepo.save(any(AstAnalysis.class))).thenAnswer(inv -> {
            AstAnalysis a = inv.getArgument(0);
            if (a.getAstId() == null) a.setAstId(1);
            return a;
        });
        when(nodeRepo.save(any(AstNode.class))).thenAnswer(inv -> inv.getArgument(0));

        service.processAndSaveAst(snippet);

        ArgumentCaptor<AstAnalysis> analysisCaptor = ArgumentCaptor.forClass(AstAnalysis.class);
        verify(analysisRepo, org.mockito.Mockito.atLeastOnce()).save(analysisCaptor.capture());
        AstAnalysis saved = analysisCaptor.getAllValues().get(analysisCaptor.getAllValues().size() - 1);

        // Gioi han hien tai la 500; phai nho hon cay dau vao 700 tang.
        assertThat(saved.getAstDepth()).isLessThanOrEqualTo(500);
        assertThat(saved.getAstNodeCount()).isLessThan(700);
        assertThat(saved.getAstNodeCount()).isGreaterThan(0);
    }

    private static AstNode deepChain(int depth) {
        AstNode root = node("Root");
        AstNode current = root;
        for (int i = 1; i < depth; i++) {
            AstNode child = node("N" + i);
            current.getChildren().add(child);
            current = child;
        }
        return root;
    }

    private static AstNode node(String type) {
        AstNode n = new AstNode();
        n.setNodeType(type);
        n.setNodeValue("");
        n.setChildren(new ArrayList<>());
        return n;
    }
}
