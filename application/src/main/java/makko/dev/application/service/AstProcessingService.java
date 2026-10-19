package makko.dev.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.domain.entity.AstAnalysis;
import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.repository.AstAnalysisRepository;
import makko.dev.domain.repository.AstNodeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class AstProcessingService {

    private static final Logger log = LoggerFactory.getLogger(AstProcessingService.class);

    private final AstAnalysisRepository astAnalysisRepository;
    private final AstNodeRepository astNodeRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Value("${app.ast-parser.executable-path:./ast_cc_parser}")
    private String parserExecutablePath;



    public AstProcessingService(AstAnalysisRepository astAnalysisRepository,
                                AstNodeRepository astNodeRepository) {
        this.astAnalysisRepository = astAnalysisRepository;
        this.astNodeRepository = astNodeRepository;
    }

    @Transactional
    public void processAndSaveAst(CodeSnippet snippet) {
        if (snippet.getNormalizedContent() == null || snippet.getNormalizedContent().isBlank()) {
            log.warn("Snippet ID {} has no content for AST parsing", snippet.getCodeId());
            return;
        }

        File tempSourceFile = null;
        File tempJsonFile = null;

        try {
            // 1. Tạo file tạm chứa code
            tempSourceFile = File.createTempFile("snippet_" + snippet.getCodeId() + "_", ".c");
            tempJsonFile = File.createTempFile("ast_" + snippet.getCodeId() + "_", ".json");

            java.nio.file.Files.writeString(tempSourceFile.toPath(), snippet.getNormalizedContent());

            // 2. Gọi C++ Parser
            ProcessBuilder pb = new ProcessBuilder(parserExecutablePath, tempSourceFile.getAbsolutePath(), "--printAST", tempJsonFile.getAbsolutePath());
            pb.redirectErrorStream(true);
            Process process = pb.start();

            int exitCode = process.waitFor();
            if (exitCode != 0) {
                log.error("C++ Parser failed with exit code {} for snippet {}", exitCode, snippet.getCodeId());
                return;
            }

            // 3. Đọc JSON output từ C++
            if (tempJsonFile.exists() && tempJsonFile.length() > 0) {
                JsonNode rootNode = objectMapper.readTree(tempJsonFile);

                // 4. Build và lưu Entity
                AstAnalysis analysis = new AstAnalysis();
                analysis.setCodeSnippet(snippet);
                analysis.setParserUsed("Bison-CPP-AST-CC");
                analysis.setParserVersion("1.0.0");
                analysis.setIsValid(true);
                analysis.setCreatedAt(LocalDateTime.now());

                List<AstNode> flatNodes = new ArrayList<>();
                buildAndFlattenAst(rootNode, null, 0, analysis, flatNodes);

                analysis.setAstNodeCount(flatNodes.size());
                // Bạn có thể tính depth ở đây nếu cần

                AstAnalysis savedAnalysis = astAnalysisRepository.save(analysis);

                // Reset ID để DB tự tăng (Auto Increment)
                for (AstNode node : flatNodes) {
                    node.setNodeId(null);
                }
                astNodeRepository.saveAll(flatNodes);

                log.info("Successfully parsed and saved AST for snippet ID: {} ({} nodes)",
                        snippet.getCodeId(), flatNodes.size());
            }

        } catch (Exception e) {
            log.error("Error processing AST for snippet ID {}: {}", snippet.getCodeId(), e.getMessage(), e);
        } finally {
            // 5. Dọn dẹp file tạm
            if (tempSourceFile != null && tempSourceFile.exists()) tempSourceFile.delete();
            if (tempJsonFile != null && tempJsonFile.exists()) tempJsonFile.delete();
        }
    }

    /**
     * Đệ quy chuyển đổi JSON tree thành AstNode Entity và làm phẳng (flatten) để saveAll
     */
    private void buildAndFlattenAst(JsonNode jsonNode, AstNode parentNode, int depth, AstAnalysis analysis, List<AstNode> flatNodes) {
        if (jsonNode == null || jsonNode.isNull()) return;

        AstNode node = new AstNode();
        node.setAstAnalysis(analysis);
        node.setParentNode(parentNode);
        node.setDepthLevel(depth);
        node.setNodeType(jsonNode.has("type") ? jsonNode.get("type").asText() : "Unknown");
        node.setNodeValue(jsonNode.has("value") ? jsonNode.get("value").asText() : "");
        node.setCreatedAt(LocalDateTime.now());

        flatNodes.add(node);

        if (jsonNode.has("children") && jsonNode.get("children").isArray()) {
            node.setChildrenCount(jsonNode.get("children").size());
            for (JsonNode childJson : jsonNode.get("children")) {
                buildAndFlattenAst(childJson, node, depth + 1, analysis, flatNodes);
            }
        } else {
            node.setChildrenCount(0);
        }
    }
}