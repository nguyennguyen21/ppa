package makko.dev.application.service.ast;

import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import makko.dev.domain.entity.AstAnalysis;
import makko.dev.domain.entity.AstNode;
import makko.dev.domain.repository.AstAnalysisRepository;
import makko.dev.domain.repository.AstNodeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Doc cay AST da luu trong DB va dung lai cay trong bo nho.
 *
 * <p>{@code AstAnalysisMapper} chi map phan header cua analysis, khong map danh
 * sach node (de tranh vong phu thuoc mapper). Vi vay moi noi can dung cay AST
 * (trich feature cho model AI, AST-CC, export dataset) phai tai node qua
 * {@link AstNodeRepository} roi moi dung cay. Lop nay gom logic do ve mot cho,
 * dong thoi cache 15 feature theo snippet de khong doc lai DB cho tung lan
 * du doan.</p>
 */
@Service
public class AstTreeService {

    private static final Logger log = LoggerFactory.getLogger(AstTreeService.class);
    private static final long FEATURE_CACHE_TTL_MS = 60_000L;

    private final AstAnalysisRepository astAnalysisRepository;
    private final AstNodeRepository astNodeRepository;
    private final ConcurrentHashMap<Integer, CachedFeatures> featureCache = new ConcurrentHashMap<>();

    private record CachedFeatures(double[] value, long expiresAt) {}

    public AstTreeService(AstAnalysisRepository astAnalysisRepository,
                          AstNodeRepository astNodeRepository) {
        this.astAnalysisRepository = astAnalysisRepository;
        this.astNodeRepository = astNodeRepository;
    }

    /**
     * 15 feature AST cua ban phan tich moi nhat cua snippet.
     *
     * @return mang 15 phan tu, hoac null neu snippet chua co AST hop le.
     */
    public double[] extractLatestFeatures(Integer codeId) {
        if (codeId == null) {
            return null;
        }
        CachedFeatures cached = featureCache.get(codeId);
        if (cached != null && cached.expiresAt() > System.currentTimeMillis()) {
            return cached.value();
        }
        try {
            AstAnalysis analysis = astAnalysisRepository.findLatestByCodeSnippetId(codeId).orElse(null);
            double[] features = extractFeatures(analysis);
            if (features != null) {
                featureCache.put(codeId, new CachedFeatures(features,
                        System.currentTimeMillis() + FEATURE_CACHE_TTL_MS));
            }
            return features;
        } catch (Exception e) {
            log.warn("Cannot load AST features for snippet {}: {}", codeId, e.getMessage());
            return null;
        }
    }

    /** Trich 15 feature tu mot analysis da co (null neu khong co cay dung duoc). */
    public double[] extractFeatures(AstAnalysis analysis) {
        if (analysis == null || isPseudoAst(analysis)) {
            return null;
        }
        AstNode root = loadTree(analysis);
        if (root == null) {
            return null;
        }
        // Cay cua parser that van dung duoc khi co loi cu phap cuc bo
        // (is_valid = false nhung node da duoc tao). Chi loai pseudo-AST.
        return MlFeatureVectorBuilder.extractAstFeatures(root, true);
    }

    /**
     * Pseudo-AST (fallback regex) khong phai cay cu phap nen khong dung cho
     * feature/AST-CC. {@code is_valid=false} cua parser that KHONG bi coi la
     * pseudo: cay van co node va van dung duoc.
     */
    public static boolean isPseudoAst(AstAnalysis analysis) {
        if (analysis == null) {
            return true;
        }
        String parser = analysis.getParserUsed();
        return parser != null && parser.toLowerCase(java.util.Locale.ROOT).contains("pseudo");
    }

    /** Tai node (neu can) va dung lai cay tu danh sach phang. */
    public AstNode loadTree(AstAnalysis analysis) {
        if (analysis == null) {
            return null;
        }
        List<AstNode> nodes = analysis.getNodes();
        if ((nodes == null || nodes.isEmpty()) && analysis.getAstId() != null) {
            nodes = astNodeRepository.findByAstId(analysis.getAstId());
        }
        return rebuildTree(nodes);
    }

    /**
     * Dung cay tu danh sach node phang: noi parent/children theo nodeId va tim root.
     * Node goc la node co depthLevel = 0 hoac khong co parent.
     */
    public AstNode rebuildTree(List<AstNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return null;
        }

        Map<Integer, AstNode> nodeMap = new HashMap<>();
        AstNode root = null;

        // 1. Map nodes va reset children de tranh node con bi lap khi doc lai tu JPA.
        for (AstNode node : nodes) {
            if (node == null || node.getNodeId() == null) {
                continue;
            }
            nodeMap.put(node.getNodeId(), node);
            node.setChildren(new ArrayList<>());
        }

        // 2. Noi lai parent -> children.
        for (AstNode node : nodes) {
            if (node == null || node.getNodeId() == null) {
                continue;
            }
            if (node.getParentNode() != null && node.getParentNode().getNodeId() != null) {
                AstNode parent = nodeMap.get(node.getParentNode().getNodeId());
                if (parent != null) {
                    parent.getChildren().add(node);
                }
            } else if (node.getDepthLevel() != null && node.getDepthLevel() == 0) {
                root = node;
            }
        }

        // 3. Fallback root detection.
        if (root == null) {
            for (AstNode node : nodes) {
                if (node != null && (node.getParentNode() == null
                        || node.getParentNode().getNodeId() == null)) {
                    root = node;
                    break;
                }
            }
        }
        return root;
    }

    /** Xoa cache khi snippet duoc reprocess (AST cu bi thay). */
    public void evict(Integer codeId) {
        if (codeId != null) {
            featureCache.remove(codeId);
        }
    }
}
