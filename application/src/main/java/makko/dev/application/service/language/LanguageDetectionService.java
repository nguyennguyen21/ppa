package makko.dev.application.service.language;

import makko.dev.domain.enums.DetectionMethod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class LanguageDetectionService {

    private static final Logger log = LoggerFactory.getLogger(LanguageDetectionService.class);
    private static final BigDecimal CONTENT_THRESHOLD = new BigDecimal("0.60");

    private final ChatModel chatModel;

    public LanguageDetectionService(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public record LanguageDetectionResult(String language, BigDecimal confidence, DetectionMethod method) {}

    // Strong patterns (weight = 2): dac trung manh cua ngon ngu
    private static final Map<String, List<Pattern>> STRONG_PATTERNS = new LinkedHashMap<>();
    // Weak patterns (weight = 1): dac trung phu
    private static final Map<String, List<Pattern>> WEAK_PATTERNS = new LinkedHashMap<>();

    private static final Map<String, String> EXTENSION_MAP = Map.ofEntries(
            Map.entry(".java", "java"), Map.entry(".py", "python"),
            Map.entry(".cpp", "cpp"), Map.entry(".cc", "cpp"), Map.entry(".cxx", "cpp"), Map.entry(".hpp", "cpp"),
            Map.entry(".c", "c"), Map.entry(".h", "c"),
            Map.entry(".cs", "csharp"), Map.entry(".js", "javascript"), Map.entry(".ts", "typescript"),
            Map.entry(".rb", "ruby"), Map.entry(".go", "go"), Map.entry(".rs", "rust"),
            Map.entry(".php", "php"), Map.entry(".swift", "swift"), Map.entry(".kt", "kotlin"),
            Map.entry(".scala", "scala"), Map.entry(".r", "r"), Map.entry(".m", "objective-c")
    );

    static {
        STRONG_PATTERNS.put("java", List.of(
                Pattern.compile("public\\s+(static\\s+)?(class|interface|enum)\\s+\\w+"),
                Pattern.compile("System\\.(out|err)\\.print"),
                Pattern.compile("import\\s+java\\."),
                Pattern.compile("static\\s+void\\s+main\\s*\\(\\s*String")));
        STRONG_PATTERNS.put("python", List.of(
                Pattern.compile("(?m)^\\s*def\\s+\\w+\\s*\\("),
                Pattern.compile("(?m)^\\s*elif\\s+.*:\\s*$"),
                Pattern.compile("print\\s*\\("),
                Pattern.compile("(?m)^\\s*import\\s+\\w+\\s*$")));
        STRONG_PATTERNS.put("cpp", List.of(
                Pattern.compile("#include\\s*<iostream>"),
                Pattern.compile("std::"),
                Pattern.compile("cout\\s*<<"),
                Pattern.compile("cin\\s*>>")));
        STRONG_PATTERNS.put("c", List.of(
                Pattern.compile("#include\\s*<stdio\\.h>"),
                Pattern.compile("#include\\s*<stdlib\\.h>"),
                Pattern.compile("printf\\s*\\("),
                Pattern.compile("scanf\\s*\\(")));
        STRONG_PATTERNS.put("csharp", List.of(
                Pattern.compile("using\\s+System;"),
                Pattern.compile("Console\\.WriteLine"),
                Pattern.compile("namespace\\s+\\w+")));
        STRONG_PATTERNS.put("javascript", List.of(
                Pattern.compile("console\\.log\\s*\\("),
                Pattern.compile("function\\s*\\w*\\s*\\("),
                Pattern.compile("=>\\s*[{(]"),
                Pattern.compile("document\\.")));
        STRONG_PATTERNS.put("typescript", List.of(
                Pattern.compile("interface\\s+\\w+"),
                Pattern.compile(":\\s*(string|number|boolean)\\b"),
                Pattern.compile("import\\s+.*\\s+from\\s+['\"]")));
        STRONG_PATTERNS.put("go", List.of(
                Pattern.compile("package\\s+main"),
                Pattern.compile("func\\s+\\w*\\s*\\("),
                Pattern.compile("fmt\\.Print")));
        STRONG_PATTERNS.put("rust", List.of(
                Pattern.compile("fn\\s+main\\s*\\("),
                Pattern.compile("let\\s+mut\\s+"),
                Pattern.compile("println!\\s*\\("),
                Pattern.compile("use\\s+std::")));
        STRONG_PATTERNS.put("php", List.of(
                Pattern.compile("<\\?php"),
                Pattern.compile("\\$\\w+\\s*="),
                Pattern.compile("echo\\s+")));
        STRONG_PATTERNS.put("ruby", List.of(
                Pattern.compile("(?m)^\\s*def\\s+\\w+"),
                Pattern.compile("puts\\s+"),
                Pattern.compile("(?m)^\\s*end\\s*$")));
        STRONG_PATTERNS.put("kotlin", List.of(
                Pattern.compile("fun\\s+main\\s*\\("),
                Pattern.compile("\\bval\\s+\\w+"),
                Pattern.compile("println\\s*\\(")));
        STRONG_PATTERNS.put("swift", List.of(
                Pattern.compile("import\\s+Foundation"),
                Pattern.compile("func\\s+\\w+\\s*\\("),
                Pattern.compile("var\\s+\\w+\\s*:")));
        STRONG_PATTERNS.put("scala", List.of(
                Pattern.compile("object\\s+\\w+"),
                Pattern.compile("extends\\s+App"),
                Pattern.compile("\\bval\\s+\\w+\\s*=")));

        WEAK_PATTERNS.put("java", List.of(Pattern.compile("@Override"), Pattern.compile("\\bnew\\s+\\w+\\(")));
        WEAK_PATTERNS.put("python", List.of(Pattern.compile("(?m):\\s*$"), Pattern.compile("#\\s.*")));
        WEAK_PATTERNS.put("javascript", List.of(Pattern.compile("\\blet\\s+\\w+"), Pattern.compile("require\\s*\\(")));
        WEAK_PATTERNS.put("cpp", List.of(Pattern.compile("template\\s*<"), Pattern.compile("\\bnew\\s+\\w+")));
        WEAK_PATTERNS.put("go", List.of(Pattern.compile(":="), Pattern.compile("\\bchan\\b")));
        WEAK_PATTERNS.put("rust", List.of(Pattern.compile("&mut\\s"), Pattern.compile("impl\\s+\\w+")));
    }

    /**
     * Cascade detection: manual -> header -> content -> extension -> AI fallback.
     */
    public LanguageDetectionResult detect(String fileName, String code, String manualLanguage) {
        // 1. MANUAL: user provided language explicitly
        if (manualLanguage != null && !manualLanguage.isBlank()) {
            return new LanguageDetectionResult(
                    manualLanguage.toLowerCase().trim(),
                    BigDecimal.ONE.setScale(4, RoundingMode.HALF_UP),
                    DetectionMethod.manual);
        }

        // 2. HEADER: shebang line (#!/usr/bin/env python3)
        LanguageDetectionResult headerResult = detectByHeader(code);
        if (headerResult != null) {
            return headerResult;
        }

        // 3. CONTENT: syntax scoring
        LanguageDetectionResult contentResult = detectByContent(code);
        String extensionLanguage = detectByExtension(fileName);

        if (contentResult != null && contentResult.confidence().compareTo(CONTENT_THRESHOLD) >= 0) {
            // Cross-validation: content and extension agree -> boost confidence
            if (extensionLanguage != null && extensionLanguage.equals(contentResult.language())) {
                BigDecimal boosted = contentResult.confidence()
                        .add(new BigDecimal("0.05"))
                        .min(new BigDecimal("0.9900"));
                return new LanguageDetectionResult(contentResult.language(), boosted, DetectionMethod.content);
            }
            return contentResult;
        }

        // 4. EXTENSION: fallback to file name
        if (extensionLanguage != null) {
            return new LanguageDetectionResult(extensionLanguage, new BigDecimal("0.8000"), DetectionMethod.extension);
        }

        if (contentResult != null) {
            return contentResult;
        }

        // 5. AI FALLBACK: only when everything else fails
        String aiLanguage = detectByAi(code);
        if (!"unknown".equals(aiLanguage)) {
            return new LanguageDetectionResult(aiLanguage, new BigDecimal("0.7000"), DetectionMethod.content);
        }

        return new LanguageDetectionResult("unknown", BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP), DetectionMethod.content);
    }

    private LanguageDetectionResult detectByHeader(String code) {
        if (code == null || code.isEmpty()) {
            return null;
        }
        String firstLine = code.split("\\r?\\n", 2)[0].toLowerCase();
        if (!firstLine.startsWith("#!")) {
            return null;
        }
        String lang = null;
        if (firstLine.contains("python")) lang = "python";
        else if (firstLine.contains("ruby")) lang = "ruby";
        else if (firstLine.contains("node")) lang = "javascript";
        else if (firstLine.contains("php")) lang = "php";

        if (lang == null) {
            return null;
        }
        return new LanguageDetectionResult(lang, new BigDecimal("0.9900"), DetectionMethod.header);
    }

    private LanguageDetectionResult detectByContent(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        Map<String, Integer> scores = new HashMap<>();

        for (Map.Entry<String, List<Pattern>> entry : STRONG_PATTERNS.entrySet()) {
            int score = 0;
            for (Pattern p : entry.getValue()) {
                if (p.matcher(code).find()) score += 2;
            }
            for (Pattern p : WEAK_PATTERNS.getOrDefault(entry.getKey(), List.of())) {
                if (p.matcher(code).find()) score += 1;
            }
            if (score > 0) {
                scores.put(entry.getKey(), score);
            }
        }

        if (scores.isEmpty()) {
            return null;
        }

        String bestLanguage = null;
        int bestScore = 0;
        for (Map.Entry<String, Integer> e : scores.entrySet()) {
            if (e.getValue() > bestScore) {
                bestScore = e.getValue();
                bestLanguage = e.getKey();
            }
        }

        double confidence = Math.min(0.95, 0.50 + 0.10 * bestScore);
        return new LanguageDetectionResult(
                bestLanguage,
                BigDecimal.valueOf(confidence).setScale(4, RoundingMode.HALF_UP),
                DetectionMethod.content);
    }

    private String detectByExtension(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            return null;
        }
        String ext = fileName.substring(fileName.lastIndexOf(".")).toLowerCase();
        return EXTENSION_MAP.get(ext);
    }

    private String detectByAi(String code) {
        if (code == null || code.isBlank()) {
            return "unknown";
        }
        String head = code.length() > 1200 ? code.substring(0, 1200) : code;

        String prompt = """
                You are a programming language identifier. Identify the language of the following code.
                Reply with ONLY ONE word from this list: java, python, cpp, c, csharp, javascript,
                typescript, go, rust, php, ruby, kotlin, swift, scala, r, objective-c.
                If you cannot decide, reply exactly: unknown
                
                Code:
                %s
                """.formatted(head).trim();

        try {
            ChatResponse response = chatModel.call(new Prompt(prompt));
            if (response != null && response.getResult() != null && response.getResult().getOutput() != null) {
                String result = response.getResult().getOutput().getText();
                if (result != null) {
                    String cleaned = result.trim().toLowerCase().replaceAll("[^a-z-]", "");
                    if (!cleaned.isEmpty()) {
                        return cleaned;
                    }
                }
            }
        } catch (Exception e) {
            log.error("AI language detection failed: {}", e.getMessage());
        }
        return "unknown";
    }
}