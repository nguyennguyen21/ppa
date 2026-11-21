package makko.dev.application.usecase.detection;

import makko.dev.application.service.similarity.ASTCCSimilarityService;
import makko.dev.application.service.similarity.ASTCCSimilarityService.AstCCResult;
import makko.dev.application.service.similarity.ASTCCSimilarityService.MatchingSubtree;
import makko.dev.domain.entity.AstAnalysis;
import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.AstAnalysisRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DetectAstPlagiarismUseCase {

    private static final Logger log = LoggerFactory.getLogger(DetectAstPlagiarismUseCase.class);
    private static final BigDecimal DEFAULT_THRESHOLD = new BigDecimal("0.40"); // 40%

    private final CodeSnippetRepository snippetRepo;
    private final AstAnalysisRepository astAnalysisRepo;
    private final ASTCCSimilarityService astCCService;

    public DetectAstPlagiarismUseCase(CodeSnippetRepository snippetRepo,
                                      AstAnalysisRepository astAnalysisRepo,
                                      ASTCCSimilarityService astCCService) {
        this.snippetRepo = snippetRepo;
        this.astAnalysisRepo = astAnalysisRepo;
        this.astCCService = astCCService;
    }

    @Transactional(readOnly = true)
    public PlagiarismReport execute(String assignmentId) {
        return execute(assignmentId, DEFAULT_THRESHOLD);
    }

    @Transactional(readOnly = true)
    public PlagiarismReport execute(String assignmentId, BigDecimal threshold) {
        log.info("Starting AST-CC plagiarism detection for assignment: {} (threshold: {})", assignmentId, threshold);
        long startTime = System.currentTimeMillis();

        // 1. Load all processed snippets
        List<CodeSnippet> snippets = snippetRepo.findByAssignmentIdAndStatus(assignmentId, SnippetStatus.processed);
        if (snippets.size() < 2) {
            log.warn("Not enough processed snippets for assignment {} (found {})", assignmentId, snippets.size());
            return new PlagiarismReport(assignmentId, snippets.size(), 0, new ArrayList<>());
        }

        // 2. Load and rebuild ASTs
        List<SnippetWithAst> snippetsWithAst = new ArrayList<>();
        for (CodeSnippet snippet : snippets) {
            // ✅ FIX: Repository trả về List<AstAnalysis> thay vì Optional
            List<AstAnalysis> analyses = astAnalysisRepo.findByCodeSnippetId(snippet.getCodeId());

            if (analyses != null && !analyses.isEmpty()) {
                // Lấy bản phân tích AST đầu tiên (hoặc mới nhất)
                AstNode root = rebuildTree(analyses.get(0));
                if (root != null) {
                    snippetsWithAst.add(new SnippetWithAst(snippet, root));
                }
            }
        }

        if (snippetsWithAst.size() < 2) {
            log.warn("Not enough valid ASTs available for comparison.");
            return new PlagiarismReport(assignmentId, snippets.size(), 0, new ArrayList<>());
        }

        log.info("Comparing {} ASTs...", snippetsWithAst.size());

        // 3. Compare all pairs O(N^2)
        List<PlagiarismMatch> matches = new ArrayList<>();
        int totalComparisons = 0;

        for (int i = 0; i < snippetsWithAst.size(); i++) {
            for (int j = i + 1; j < snippetsWithAst.size(); j++) {
                SnippetWithAst a = snippetsWithAst.get(i);
                SnippetWithAst b = snippetsWithAst.get(j);

                AstCCResult result = astCCService.calculateSimilarity(a.root(), b.root());
                totalComparisons++;

                if (result.similarityDecimal().compareTo(threshold) >= 0) {
                    List<MatchDetail> details = new ArrayList<>();
                    int maxDetails = Math.min(5, result.topMatches().size()); // Top 5 largest matching subtrees
                    for (int k = 0; k < maxDetails; k++) {
                        MatchingSubtree ms = result.topMatches().get(k);
                        details.add(new MatchDetail(
                                ms.nodeDescription(),
                                ms.subtreeSize(),
                                getLineNumber(ms.originalNode()),
                                getLineNumber(ms.suspectedNode())
                        ));
                    }

                    matches.add(new PlagiarismMatch(
                            a.snippet().getCodeId(), a.snippet().getStudentName(), a.snippet().getFileName(),
                            b.snippet().getCodeId(), b.snippet().getStudentName(), b.snippet().getFileName(),
                            result.similarityDecimal(), result.scorePercent(),
                            result.intersectionSize(), result.unionSize(),
                            determineSeverity(result.similarityDecimal()),
                            details
                    ));
                }
            }
        }

        // Sort by similarity descending
        matches.sort((a, b) -> b.similarity().compareTo(a.similarity()));

        long endTime = System.currentTimeMillis();
        log.info("AST-CC detection completed: {} matches found in {} comparisons ({} ms)",
                matches.size(), totalComparisons, (endTime - startTime));

        return new PlagiarismReport(assignmentId, snippets.size(), totalComparisons, matches);
    }

    // ==================== AST Tree Reconstruction ====================

    /**
     * Rebuilds the AstNode tree structure from the flat list of nodes stored in AstAnalysis.
     */
    private AstNode rebuildTree(AstAnalysis analysis) {
        List<AstNode> nodes = analysis.getNodes();
        if (nodes == null || nodes.isEmpty()) return null;

        Map<Integer, AstNode> nodeMap = new HashMap<>();
        AstNode root = null;

        // 1. Map nodes and reset children list to avoid JPA duplicates
        for (AstNode node : nodes) {
            nodeMap.put(node.getNodeId(), node);
            node.setChildren(new ArrayList<>());
        }

        // 2. Re-link parents and children
        for (AstNode node : nodes) {
            if (node.getParentNode() != null && node.getParentNode().getNodeId() != null) {
                AstNode parent = nodeMap.get(node.getParentNode().getNodeId());
                if (parent != null) {
                    parent.getChildren().add(node);
                }
            } else if (node.getDepthLevel() != null && node.getDepthLevel() == 0) {
                root = node;
            }
        }

        // 3. Fallback root detection
        if (root == null) {
            for (AstNode node : nodes) {
                if (node.getParentNode() == null || node.getParentNode().getNodeId() == null) {
                    root = node;
                    break;
                }
            }
        }

        return root;
    }

    private int getLineNumber(AstNode node) {
        return (node != null && node.getPositionStart() != null) ? node.getPositionStart() : -1;
    }

    private String determineSeverity(BigDecimal similarity) {
        double sim = similarity.doubleValue();
        if (sim >= 0.90) return "CRITICAL";
        if (sim >= 0.75) return "HIGH";
        if (sim >= 0.60) return "MEDIUM";
        if (sim >= 0.40) return "LOW";
        return "NONE";
    }

    // ==================== DTOs / Records ====================

    private record SnippetWithAst(CodeSnippet snippet, AstNode root) {}

    public record PlagiarismReport(
            String assignmentId,
            int totalSnippets,
            int totalComparisons,
            List<PlagiarismMatch> matches
    ) {}

    public record PlagiarismMatch(
            Integer snippetId1, String studentName1, String fileName1,
            Integer snippetId2, String studentName2, String fileName2,
            BigDecimal similarity, int scorePercent,
            int intersectionSize, int unionSize,
            String severity,
            List<MatchDetail> topMatches
    ) {}

    public record MatchDetail(
            String nodeDescription,
            long subtreeSize,
            int lineNumber1,
            int lineNumber2
    ) {}
}

