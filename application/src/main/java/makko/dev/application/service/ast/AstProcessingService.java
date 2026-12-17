package makko.dev.application.service.ast;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.application.dto.result.ParseResult;
import makko.dev.domain.entity.AstAnalysis;
import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.application.service.ast.AstParserService;
import makko.dev.domain.repository.AstAnalysisRepository;
import makko.dev.domain.repository.AstNodeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AstProcessingService {

    private static final Logger log = LoggerFactory.getLogger(AstProcessingService.class);

    private final AstAnalysisRepository astAnalysisRepository;
    private final AstNodeRepository astNodeRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private AstParserService astParserService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setAstParserService(AstParserService astParserService) {
        this.astParserService = astParserService;
    }

    /**
     * Optional: xoa cache feature AST cua snippet sau khi parse lai, de du doan
     * AI/export doc dung cay moi thay vi ban cache cu (TTL 60s).
     */
    private AstTreeService astTreeService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setAstTreeService(AstTreeService astTreeService) {
        this.astTreeService = astTreeService;
    }

    @Value("${app.ast-parser.executable-path:./ast_cc_parser}")
    private String parserExecutablePath;

    // ✅ Regex patterns cho Fallback Pseudo-AST (Dùng khi thiếu file C++ Parser)
    // ✅ IMPROVED: broader patterns covering more C/C++ constructs
    private static final Pattern FUNC_PATTERN = Pattern.compile("\\b([a-zA-Z_]\\w*(?:::\\w+)*)\\s+([a-zA-Z_]\\w*)\\s*\\([^)]*\\)\\s*\\{");
    private static final Pattern CLASS_PATTERN = Pattern.compile("\\b(class|struct)\\s+([a-zA-Z_]\\w*)\\b");
    private static final Pattern NAMESPACE_PATTERN = Pattern.compile("\\bnamespace\\s+([a-zA-Z_]\\w*)\\b");
    private static final Pattern TEMPLATE_PATTERN = Pattern.compile("\\btemplate\\s*<[^>]*>");
    private static final Pattern CONTROL_FLOW_PATTERN = Pattern.compile("\\b(if|else|for|while|do|switch|return|case|break|continue)\\b");
    private static final Pattern DECLARATION_PATTERN = Pattern.compile("\\b(int|float|double|char|long|short|void|unsigned|signed|bool|string|auto|size_t)\\s+[a-zA-Z_]\\w*");

    // Gioi han an toan cho parser C++ de tranh treo worker / qua tai bo nho.
    private static final long PARSER_TIMEOUT_SECONDS = 30;
    private static final long MAX_AST_JSON_BYTES = 2L * 1024 * 1024; // 2MB
    private static final int MAX_AST_DEPTH = 500;
    private static final int MAX_PARSER_OUTPUT_BYTES = 64 * 1024;

    // ✅ FIX LỖI THREAD-SAFETY: Đóng gói vào class local để mỗi luồng xử lý có bộ đếm riêng biệt
    private static class AstMetrics {
        int maxDepth = 0;
        int leafCount = 0;
        int branchCount = 0;
    }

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

        // [FIX REPROCESS] Truoc khi luu AST moi, xoa analysis + nodes cu cua snippet
        // (processAndSaveAst khong he kiem tra trung lap: luu lai se sinh them nhieu
        // bo ast_agiarism/ast_nodes cho cung snippet). FK ast_nodes_ibfk_1 ON DELETE
        // CASCADE nen xoa analysis se don luon toan bo nodes con lai.
        if (snippet.getCodeId() != null) {
            // AST sap bi thay -> bo cache feature de khong tra feature cu.
            if (astTreeService != null) {
                astTreeService.evict(snippet.getCodeId());
            }
            int removed = astAnalysisRepository.findByCodeSnippetId(snippet.getCodeId()).size();
            if (removed > 0) {
                log.info("♻️ Reprocess AST snippet ID {}: removing {} stale AST analysis record(s).",
                        snippet.getCodeId(), removed);
                astAnalysisRepository.deleteByCodeSnippetId(snippet.getCodeId());
            }
        }

        long startTime = System.currentTimeMillis();
        String codeHash = generateSha256(snippet.getNormalizedContent());

        // Controlled Java C/C++ parser path (connected through AstParserService).
        if (astParserService != null) {
            try {
                ParseResult parseResult = astParserService.parse(snippet.getNormalizedContent(), snippet.getLanguage());
                AstNode rootNode = parseResult != null ? parseResult.getAst() : null;
                List<String> errors = parseResult != null ? parseResult.getErrors() : List.of();
                if (rootNode != null) {
                    AstAnalysis analysis = createBaseAnalysis(snippet, codeHash, startTime);
                    analysis.setParserUsed("Controlled-C-Cpp-Parser");
                    analysis.setIsValid(errors == null || errors.isEmpty());
                    analysis.setParseErrors(errors == null || errors.isEmpty() ? "" : String.join("; ", errors));

                    Map<String, Object> jsonTree = astNodeToJson(rootNode);
                    analysis.setAstJson(objectMapper.writeValueAsString(jsonTree));

                    AstAnalysis savedAnalysis = astAnalysisRepository.save(analysis);

                    AstMetrics metrics = new AstMetrics();
                    List<AstNode> flatNodes = new ArrayList<>();
                    flattenAstNode(rootNode, null, 0, savedAnalysis, flatNodes, metrics);

                    savedAnalysis.setAstNodeCount(flatNodes.size());
                    savedAnalysis.setAstDepth(metrics.maxDepth);
                    savedAnalysis.setAstBranchCount(metrics.branchCount);
                    savedAnalysis.setAstLeafCount(metrics.leafCount);
                    astAnalysisRepository.save(savedAnalysis);

                    Map<AstNode, AstNode> domainToManaged = new IdentityHashMap<>();
                    for (AstNode node : flatNodes) {
                        AstNode originalParent = node.getParentNode();
                        node.setParentNode(null);
                        AstNode managedNode = astNodeRepository.save(node);
                        domainToManaged.put(node, managedNode);
                        node.setParentNode(originalParent);
                    }
                    for (AstNode node : flatNodes) {
                        AstNode originalParent = node.getParentNode();
                        if (originalParent != null) {
                            AstNode managedNode = domainToManaged.get(node);
                            AstNode managedParent = domainToManaged.get(originalParent);
                            if (managedNode != null && managedParent != null) {
                                managedNode.setParentNode(managedParent);
                                astNodeRepository.save(managedNode);
                            }
                        }
                    }

                    log.info("✅ Successfully parsed controlled C/C++ AST for snippet ID: {} ({} nodes, depth {}) in {} ms",
                            snippet.getCodeId(), flatNodes.size(), metrics.maxDepth, (System.currentTimeMillis() - startTime));
                    return;
                }

                boolean unsupportedLanguage = errors != null && errors.stream()
                        .anyMatch(e -> e != null && e.startsWith("Unsupported language"));
                if (astParserService != null && unsupportedLanguage) {
                    log.warn("Controlled parser does not support language for snippet ID {}. Skipping legacy fallback.",
                            snippet.getCodeId());
                    return;
                }
            } catch (Exception e) {
                log.warn("Controlled parser failed for snippet {}: {}. Falling back to legacy parser.",
                        snippet.getCodeId(), e.getMessage());
            }
        }

        // ✅ FIX 1 (GUARD): Kiểm tra sự tồn tại của file thực thi C++
        File executableFile = new File(parserExecutablePath);
        if (!executableFile.exists()) {
            File exeFile = new File(parserExecutablePath + ".exe");
            if (exeFile.exists()) {
                executableFile = exeFile;
            } else {
                log.warn("⚠️ Không tìm thấy C++ Parser tại '{}'. Tự động sử dụng Fallback Pseudo-AST (Java Regex) cho snippet ID {}.",
                        parserExecutablePath, snippet.getCodeId());
                generateJavaBasedPseudoAst(snippet, codeHash, startTime);
                return;
            }
        }

        File tempSourceFile = null;
        File tempJsonFile = null;

        try {
            // 1. Tạo file tạm
            tempSourceFile = File.createTempFile("snippet_" + snippet.getCodeId() + "_", ".c");
            tempJsonFile = File.createTempFile("ast_" + snippet.getCodeId() + "_", ".json");
            java.nio.file.Files.writeString(tempSourceFile.toPath(), snippet.getNormalizedContent());

            // 2. Gọi C++ Parser (Sử dụng Absolute Path)
            ProcessBuilder pb = new ProcessBuilder(
                    executableFile.getAbsolutePath(),
                    tempSourceFile.getAbsolutePath(),
                    "--printAST",
                    tempJsonFile.getAbsolutePath()
            );
            pb.redirectErrorStream(true);
            Process process = pb.start();
            // Doc/xa output de tranh day pipe lam process bi block.
            drainProcessOutput(process);

            boolean finished = process.waitFor(PARSER_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                log.error("C++ Parser timed out after {}s for snippet {}. Fallback to Pseudo-AST.",
                        PARSER_TIMEOUT_SECONDS, snippet.getCodeId());
                generateJavaBasedPseudoAst(snippet, codeHash, startTime);
                return;
            }

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                log.error("C++ Parser failed with exit code {} for snippet {}. Fallback to Pseudo-AST.", exitCode, snippet.getCodeId());
                generateJavaBasedPseudoAst(snippet, codeHash, startTime);
                return;
            }

            // 3. Đọc JSON output từ C++
            if (tempJsonFile.exists() && tempJsonFile.length() > 0) {
                if (tempJsonFile.length() > MAX_AST_JSON_BYTES) {
                    log.error("C++ Parser produced oversized AST JSON ({} bytes) for snippet {}. Fallback to Pseudo-AST.",
                            tempJsonFile.length(), snippet.getCodeId());
                    generateJavaBasedPseudoAst(snippet, codeHash, startTime);
                    return;
                }
                JsonNode rootNode = objectMapper.readTree(tempJsonFile);
                String jsonContent = java.nio.file.Files.readString(tempJsonFile.toPath());

                AstAnalysis analysis = createBaseAnalysis(snippet, codeHash, startTime);
                analysis.setParserUsed("Bison-CPP-AST-CC");
                analysis.setAstJson(jsonContent);

                // Lưu analysis trước để có managed instance
                AstAnalysis savedAnalysis = astAnalysisRepository.save(analysis);

                AstMetrics metrics = new AstMetrics();
                List<AstNode> flatNodes = new ArrayList<>();
                buildAndFlattenAst(rootNode, null, 0, savedAnalysis, flatNodes, metrics);

                // Cập nhật metrics trên managed instance
                savedAnalysis.setAstNodeCount(flatNodes.size());
                savedAnalysis.setAstDepth(metrics.maxDepth);
                savedAnalysis.setAstBranchCount(metrics.branchCount);
                savedAnalysis.setAstLeafCount(metrics.leafCount);
                astAnalysisRepository.save(savedAnalysis);

                // 🔥 FIX TRIỆT ĐỂ: TWO-PHASE SAVE (LƯU 2 PHA) 🔥
                // Sử dụng IdentityHashMap để map Domain Node -> Managed Node (đã có ID)
                Map<AstNode, AstNode> domainToManaged = new IdentityHashMap<>();

                // Phase 1: Lưu tất cả nodes với parent = null để DB cấp ID và biến chúng thành managed entity
                for (AstNode node : flatNodes) {
                    AstNode originalParent = node.getParentNode();
                    node.setParentNode(null); // Tạm thời ngắt liên kết cha-con

                    AstNode managedNode = astNodeRepository.save(node);
                    domainToManaged.put(node, managedNode);

                    node.setParentNode(originalParent); // Gán lại để Phase 2 có thể lookup
                }

                // Phase 2: Gán lại cha-con bằng các managed instance và update
                for (AstNode node : flatNodes) {
                    AstNode originalParent = node.getParentNode();
                    if (originalParent != null) {
                        AstNode managedNode = domainToManaged.get(node);
                        AstNode managedParent = domainToManaged.get(originalParent);

                        if (managedNode != null && managedParent != null) {
                            managedNode.setParentNode(managedParent);
                            astNodeRepository.save(managedNode); // Update foreign key (sẽ sinh ra lệnh UPDATE parent_node_id)
                        }
                    }
                }

                log.info("✅ Successfully parsed C++ AST for snippet ID: {} ({} nodes, depth {}) in {} ms",
                        snippet.getCodeId(), flatNodes.size(), metrics.maxDepth, (System.currentTimeMillis() - startTime));
            } else {
                log.warn("C++ Parser produced empty JSON for snippet {}. Fallback to Pseudo-AST.", snippet.getCodeId());
                generateJavaBasedPseudoAst(snippet, codeHash, startTime);
            }

        } catch (Exception e) {
            log.error("Error processing AST for snippet ID {}: {}. Fallback to Pseudo-AST.", snippet.getCodeId(), e.getMessage(), e);
            generateJavaBasedPseudoAst(snippet, codeHash, startTime);
        } finally {
            // 4. Dọn dẹp file tạm
            if (tempSourceFile != null && tempSourceFile.exists()) tempSourceFile.delete();
            if (tempJsonFile != null && tempJsonFile.exists()) tempJsonFile.delete();
        }
    }

    /**
     * ✅ FALLBACK: Pseudo-AST Generator (Dùng Regex)
     * Đảm bảo không bao giờ để Database bị thiếu dữ liệu AST khi C++ Parser lỗi.
     */
    private void generateJavaBasedPseudoAst(CodeSnippet snippet, String codeHash, long startTime) {
        String code = snippet.getNormalizedContent();

        AstAnalysis analysis = createBaseAnalysis(snippet, codeHash, startTime);
        analysis.setParserUsed("Java-Heuristic-Pseudo-AST");
        // Pseudo-AST chỉ là kết quả suy luận bằng Regex -> không được coi là AST cú pháp hợp lệ.
        analysis.setIsValid(false);
        analysis.setAstJson("{\"type\":\"Pseudo-AST\",\"note\":\"Generated by Java Regex Fallback\"}");
        analysis.setParseErrors("Fallback to Java Heuristic Pseudo-AST: C++ parser unavailable or failed");

        AstAnalysis savedAnalysis = astAnalysisRepository.save(analysis);
        List<AstNode> flatNodes = new ArrayList<>();

        AstNode root = createNode(savedAnalysis, null, 0, "TranslationUnit", "Root");
        flatNodes.add(root); // Root được thêm ĐẦU TIÊN, đảm bảo thứ tự Pre-order

        int childrenCount = 0;
        int funcCount = 0;
        int controlCount = 0;
        int declCount = 0;
        int classCount = 0;
        int namespaceCount = 0;
        int templateCount = 0;

        // 1. Tìm Function Definitions
        Matcher funcMatcher = FUNC_PATTERN.matcher(code);
        while (funcMatcher.find()) {
            String funcName = funcMatcher.group(2);
            if (!funcName.matches("if|for|while|switch|return|else|do|case")) {
                AstNode fn = createNode(savedAnalysis, root, 1, "FunctionDefinition", funcName);
                fn.setLineNumber(lineNumberOf(code, funcMatcher.start()));
                flatNodes.add(fn);
                root.getChildren().add(fn);
                childrenCount++;
                funcCount++;
            }
        }

        // 2. Tìm Class/Struct Definitions
        Matcher classMatcher = CLASS_PATTERN.matcher(code);
        while (classMatcher.find()) {
            String kind = classMatcher.group(1);
            String name = classMatcher.group(2);
            AstNode cn = createNode(savedAnalysis, root, 1, "ClassDefinition", kind + " " + name);
            cn.setLineNumber(lineNumberOf(code, classMatcher.start()));
            flatNodes.add(cn);
            root.getChildren().add(cn);
            childrenCount++;
            classCount++;
        }

        // 3. Tìm Namespace Definitions
        Matcher nsMatcher = NAMESPACE_PATTERN.matcher(code);
        while (nsMatcher.find()) {
            String name = nsMatcher.group(1);
            AstNode nn = createNode(savedAnalysis, root, 1, "NamespaceDefinition", name);
            nn.setLineNumber(lineNumberOf(code, nsMatcher.start()));
            flatNodes.add(nn);
            root.getChildren().add(nn);
            childrenCount++;
            namespaceCount++;
        }

        // 4. Tìm Template Declarations
        Matcher tmplMatcher = TEMPLATE_PATTERN.matcher(code);
        while (tmplMatcher.find()) {
            AstNode tn = createNode(savedAnalysis, root, 1, "TemplateDeclaration", tmplMatcher.group());
            tn.setLineNumber(lineNumberOf(code, tmplMatcher.start()));
            flatNodes.add(tn);
            root.getChildren().add(tn);
            childrenCount++;
            templateCount++;
        }

        // 5. Tìm Control Flow Statements
        Matcher controlMatcher = CONTROL_FLOW_PATTERN.matcher(code);
        while (controlMatcher.find()) {
            String keyword = controlMatcher.group(1);
            String nodeType = keyword.substring(0, 1).toUpperCase() + keyword.substring(1) + "Statement";
            AstNode cn = createNode(savedAnalysis, root, 2, nodeType, keyword);
            cn.setLineNumber(lineNumberOf(code, controlMatcher.start()));
            flatNodes.add(cn);
            root.getChildren().add(cn);
            childrenCount++;
            controlCount++;
        }

        // 6. Tìm Variable Declarations
        Matcher declMatcher = DECLARATION_PATTERN.matcher(code);
        while (declMatcher.find()) {
            String declType = declMatcher.group(1);
            AstNode dn = createNode(savedAnalysis, root, 2, "VariableDeclaration", declType);
            dn.setLineNumber(lineNumberOf(code, declMatcher.start()));
            flatNodes.add(dn);
            root.getChildren().add(dn);
            childrenCount++;
            declCount++;
        }

        root.setChildrenCount(childrenCount);

        // ✅ IMPROVED: compute actual max depth from brace nesting instead of hardcoded 2
        int maxDepth = computeMaxBraceDepth(code);
        if (maxDepth < 1 && (funcCount > 0 || classCount > 0)) maxDepth = 1;
        if (maxDepth < 2 && (controlCount > 0 || declCount > 0)) maxDepth = 2;

        savedAnalysis.setAstNodeCount(flatNodes.size());
        savedAnalysis.setAstDepth(maxDepth);
        savedAnalysis.setAstBranchCount(funcCount + classCount + namespaceCount + 1); // +1 là node Root
        savedAnalysis.setAstLeafCount(controlCount + declCount);

        astAnalysisRepository.save(savedAnalysis);

        // 🔥 FIX TRIỆT ĐỂ: TWO-PHASE SAVE (LƯU 2 PHA) 🔥
        Map<AstNode, AstNode> domainToManaged = new IdentityHashMap<>();

        // Phase 1: Lưu tất cả nodes với parent = null để DB cấp ID
        for (AstNode node : flatNodes) {
            AstNode originalParent = node.getParentNode();
            node.setParentNode(null); // Tạm thời ngắt liên kết cha-con

            AstNode managedNode = astNodeRepository.save(node);
            domainToManaged.put(node, managedNode);

            node.setParentNode(originalParent);
        }

        // Phase 2: Gán lại cha-con bằng các managed instance và update
        for (AstNode node : flatNodes) {
            AstNode originalParent = node.getParentNode();
            if (originalParent != null) {
                AstNode managedNode = domainToManaged.get(node);
                AstNode managedParent = domainToManaged.get(originalParent);

                if (managedNode != null && managedParent != null) {
                    managedNode.setParentNode(managedParent);
                    astNodeRepository.save(managedNode); // Update foreign key
                }
            }
        }

        log.info("✅ Saved Fallback Pseudo-AST for snippet ID: {} ({} nodes, depth {}) in {} ms",
                snippet.getCodeId(), flatNodes.size(), maxDepth, (System.currentTimeMillis() - startTime));
    }

    /**
     * Tạo AstAnalysis object với TẤT CẢ giá trị mặc định.
     * FIX LỖI: Ngăn chặn triệt để lỗi "Column '...' cannot be null" của MySQL.
     */
    private AstAnalysis createBaseAnalysis(CodeSnippet snippet, String codeHash, long startTime) {
        AstAnalysis analysis = new AstAnalysis();
        analysis.setCodeSnippet(snippet);
        analysis.setParserVersion("1.0.0");
        analysis.setIsValid(true);
        analysis.setCreatedAt(LocalDateTime.now());
        analysis.setUpdatedAt(LocalDateTime.now());

        analysis.setAstNodeCount(0);
        analysis.setAstDepth(0);
        analysis.setAstBranchCount(0);
        analysis.setAstLeafCount(0);
        analysis.setAstHash(codeHash);
        analysis.setAstJson("");
        analysis.setParseErrors("");
        analysis.setParsingTimeMs(BigDecimal.valueOf(System.currentTimeMillis() - startTime));

        return analysis;
    }

    /**
     * Compute maximum brace nesting depth by scanning the code.
     * Strings and comments are skipped to avoid false braces.
     */
    private int computeMaxBraceDepth(String code) {
        if (code == null || code.isEmpty()) return 0;
        int depth = 0;
        int maxDepth = 0;
        boolean inLineComment = false;
        boolean inBlockComment = false;
        boolean inString = false;
        boolean inChar = false;
        int i = 0;
        int n = code.length();
        while (i < n) {
            char c = code.charAt(i);
            if (inLineComment) {
                if (c == '\n') inLineComment = false;
                i++;
                continue;
            }
            if (inBlockComment) {
                if (c == '*' && i + 1 < n && code.charAt(i + 1) == '/') {
                    inBlockComment = false;
                    i += 2;
                } else {
                    i++;
                }
                continue;
            }
            if (inString) {
                if (c == '\\' && i + 1 < n) { i += 2; continue; }
                if (c == '"') inString = false;
                i++;
                continue;
            }
            if (inChar) {
                if (c == '\\' && i + 1 < n) { i += 2; continue; }
                if (c == '\'') inChar = false;
                i++;
                continue;
            }
            if (c == '/' && i + 1 < n) {
                if (code.charAt(i + 1) == '/') { inLineComment = true; i += 2; continue; }
                if (code.charAt(i + 1) == '*') { inBlockComment = true; i += 2; continue; }
            }
            if (c == '"') { inString = true; i++; continue; }
            if (c == '\'') { inChar = true; i++; continue; }
            if (c == '{') {
                depth++;
                if (depth > maxDepth) maxDepth = depth;
            } else if (c == '}') {
                if (depth > 0) depth--;
            }
            i++;
        }
        return maxDepth;
    }

    /**
     * Compute 1-based line number for a character offset in code.
     */
    private int lineNumberOf(String code, int offset) {
        if (code == null || offset <= 0) return 1;
        int line = 1;
        int end = Math.min(offset, code.length());
        for (int i = 0; i < end; i++) {
            if (code.charAt(i) == '\n') line++;
        }
        return line;
    }

    /**
     * Helper tạo AstNode
     */
    private AstNode createNode(AstAnalysis analysis, AstNode parent, int depth, String type, String value) {
        AstNode node = new AstNode();
        node.setAstAnalysis(analysis);
        node.setParentNode(parent);
        node.setDepthLevel(depth);
        node.setNodeType(type);
        node.setNodeValue(value);
        node.setChildrenCount(0);
        node.setCreatedAt(LocalDateTime.now());
        return node;
    }

    /**
     * Đệ quy JSON tree thành AstNode Entity và làm phẳng (flatten) để lưu.
     * Đồng thời đo lường Depth, Leaf Count, Branch Count.
     */
    /**
     * Đệ quy JSON tree thành AstNode Entity và làm phẳng (flatten) để lưu.
     * Đồng thời đo lường Depth, Leaf Count, Branch Count.
     * ✅ FIX: populate children list để AST-CC subtree matching hoạt động đúng.
     */
    private AstNode buildAndFlattenAst(JsonNode jsonNode, AstNode parentNode, int depth, AstAnalysis analysis, List<AstNode> flatNodes, AstMetrics metrics) {
        if (jsonNode == null || jsonNode.isNull()) return null;

        if (depth > MAX_AST_DEPTH) {
            log.warn("AST depth exceeds limit {} for snippet analysis {}, truncating subtree", MAX_AST_DEPTH,
                    analysis.getCodeSnippet() != null ? analysis.getCodeSnippet().getCodeId() : "unknown");
            metrics.leafCount++;
            return null;
        }

        if (depth > metrics.maxDepth) metrics.maxDepth = depth;

        AstNode node = new AstNode();
        node.setAstAnalysis(analysis);
        node.setParentNode(parentNode);
        node.setDepthLevel(depth);
        node.setNodeType(jsonNode.has("type") ? jsonNode.get("type").asText() : "Unknown");
        node.setNodeValue(jsonNode.has("value") ? jsonNode.get("value").asText() : "");
        // ✅ Track line number if provided by parser (C++ parser may emit "line"/"loc"/"lineNumber")
        Integer ln = null;
        for (String key : new String[]{"line", "lineNumber", "loc", "lineno"}) {
            if (jsonNode.has(key) && jsonNode.get(key).canConvertToInt()) {
                ln = jsonNode.get(key).asInt();
                break;
            }
            if (jsonNode.has(key) && jsonNode.get(key).has("line") && jsonNode.get(key).get("line").canConvertToInt()) {
                ln = jsonNode.get(key).get("line").asInt();
                break;
            }
        }
        node.setLineNumber(ln);
        node.setCreatedAt(LocalDateTime.now());

        flatNodes.add(node);

        if (jsonNode.has("children") && jsonNode.get("children").isArray() && jsonNode.get("children").size() > 0) {
            node.setChildrenCount(jsonNode.get("children").size());
            metrics.branchCount++;
            for (JsonNode childJson : jsonNode.get("children")) {
                AstNode childNode = buildAndFlattenAst(childJson, node, depth + 1, analysis, flatNodes, metrics);
                if (childNode != null) {
                    node.getChildren().add(childNode);
                }
            }
        } else {
            node.setChildrenCount(0);
            metrics.leafCount++;
        }
        return node;
    }

    /**
     * Convert the controlled parser's in-memory AST into a JSON-friendly tree.
     */
    private Map<String, Object> astNodeToJson(AstNode node) {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        if (node == null) return map;
        map.put("type", node.getNodeType() == null ? "Unknown" : node.getNodeType());
        map.put("value", node.getNodeValue() == null ? "" : node.getNodeValue());
        if (node.getLineNumber() != null) map.put("line", node.getLineNumber());
        List<Map<String, Object>> children = new ArrayList<>();
        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                children.add(astNodeToJson(child));
            }
        }
        map.put("children", children);
        return map;
    }

    /**
     * Flatten the controlled parser's AST into AstNode entities.
     */
    private AstNode flattenAstNode(AstNode sourceNode, AstNode parentNode, int depth,
                                  AstAnalysis analysis, List<AstNode> flatNodes, AstMetrics metrics) {
        if (sourceNode == null) return null;
        if (depth > MAX_AST_DEPTH) {
            log.warn("AST depth exceeds limit {} for snippet analysis {}, truncating subtree", MAX_AST_DEPTH,
                    analysis.getCodeSnippet() != null ? analysis.getCodeSnippet().getCodeId() : "unknown");
            metrics.leafCount++;
            return null;
        }
        if (depth > metrics.maxDepth) metrics.maxDepth = depth;
        AstNode node = new AstNode();
        node.setAstAnalysis(analysis);
        node.setParentNode(parentNode);
        node.setDepthLevel(depth);
        node.setNodeType(sourceNode.getNodeType() == null ? "Unknown" : sourceNode.getNodeType());
        node.setNodeValue(sourceNode.getNodeValue() == null ? "" : sourceNode.getNodeValue());
        node.setLineNumber(sourceNode.getLineNumber());
        node.setCreatedAt(java.time.LocalDateTime.now());
        flatNodes.add(node);
        if (sourceNode.getChildren() != null && !sourceNode.getChildren().isEmpty()) {
            node.setChildrenCount(sourceNode.getChildren().size());
            metrics.branchCount++;
            for (AstNode childSource : sourceNode.getChildren()) {
                AstNode child = flattenAstNode(childSource, node, depth + 1, analysis, flatNodes, metrics);
                if (child != null) node.getChildren().add(child);
            }
        } else {
            node.setChildrenCount(0);
            metrics.leafCount++;
        }
        return node;
    }

    /**
     * Doc va xa output cua process parser de tranh day bo dem pipe.
     * Khong luu noi dung output (chi can exit code/timeout), nhung phai drain
     * vi redirectErrorStream(true) da gom stderr vao stdout.
     */
    private void drainProcessOutput(Process process) {
        Thread t = new Thread(() -> {
            try (InputStream is = process.getInputStream()) {
                byte[] buf = new byte[1024];
                int readTotal = 0;
                while (is.read(buf) != -1) {
                    readTotal += buf.length;
                    if (readTotal >= MAX_PARSER_OUTPUT_BYTES) {
                        // Tiep tuc drain nhung khong luu them de gioi han bo nho.
                        readTotal = MAX_PARSER_OUTPUT_BYTES;
                    }
                }
            } catch (Exception ignored) {
                // Process co the bi destroy/close trong luc drain.
            }
        }, "ast-parser-drain");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Hàm băm SHA-256 dùng để tạo AST Hash, giúp so sánh nhanh 2 đoạn code có identical hay không.
     */
    private String generateSha256(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder(2 * hash.length);
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            log.warn("Failed to generate SHA-256, falling back to hashCode", e);
            return String.valueOf(content.hashCode());
        }
    }
}