package makko.dev.application.service.similarity;

import makko.dev.domain.entity.AstNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * AST-CC (AST Count-Coefficient) Similarity Service.
 * Implements Jaccard similarity on multisets of subtree signatures.
 */
@Service
public class ASTCCSimilarityService {

    private static final Logger log = LoggerFactory.getLogger(ASTCCSimilarityService.class);

    // --- Records for internal processing ---
    public record SubtreeSignature(long hash, long size) {}
    public record NodeInfo(AstNode node, long subtreeHash, long subtreeSize) {}
    public record MatchingSubtree(AstNode originalNode, AstNode suspectedNode, long subtreeSize, String nodeDescription) {}

    public record AstCCResult(
            int scorePercent,
            BigDecimal similarityDecimal,
            int intersectionSize,
            int unionSize,
            int astSize1,
            int astSize2,
            List<MatchingSubtree> topMatches
    ) {}

    /**
     * Calculate AST-CC similarity between two AST root nodes.
     */
    public AstCCResult calculateSimilarity(AstNode root1, AstNode root2) {
        if (root1 == null && root2 == null) {
            return new AstCCResult(100, BigDecimal.ONE, 0, 0, 0, 0, Collections.emptyList());
        }
        if (root1 == null || root2 == null) {
            return new AstCCResult(0, BigDecimal.ZERO, 0, 0,
                    root1 != null ? countNodes(root1) : 0,
                    root2 != null ? countNodes(root2) : 0,
                    Collections.emptyList());
        }

        long startTime = System.currentTimeMillis();

        // 1. Extract subtree info (hash + size) for both trees
        List<NodeInfo> infos1 = extractSubtreeInfos(root1);
        List<NodeInfo> infos2 = extractSubtreeInfos(root2);

        // 2. Count frequencies of each signature (Multiset)
        Map<SubtreeSignature, Integer> counts1 = new HashMap<>();
        Map<SubtreeSignature, List<NodeInfo>> map1 = new HashMap<>();
        for (NodeInfo info : infos1) {
            SubtreeSignature sig = new SubtreeSignature(info.subtreeHash(), info.subtreeSize());
            counts1.merge(sig, 1, Integer::sum);
            map1.computeIfAbsent(sig, k -> new ArrayList<>()).add(info);
        }

        Map<SubtreeSignature, Integer> counts2 = new HashMap<>();
        Map<SubtreeSignature, List<NodeInfo>> map2 = new HashMap<>();
        for (NodeInfo info : infos2) {
            SubtreeSignature sig = new SubtreeSignature(info.subtreeHash(), info.subtreeSize());
            counts2.merge(sig, 1, Integer::sum);
            map2.computeIfAbsent(sig, k -> new ArrayList<>()).add(info);
        }

        // 3. Calculate Jaccard Intersection and Union
        Set<SubtreeSignature> allSigs = new HashSet<>();
        allSigs.addAll(counts1.keySet());
        allSigs.addAll(counts2.keySet());

        int intersection = 0;
        int union = 0;
        List<MatchingSubtree> rawMatches = new ArrayList<>();

        for (SubtreeSignature sig : allSigs) {
            int c1 = counts1.getOrDefault(sig, 0);
            int c2 = counts2.getOrDefault(sig, 0);

            intersection += Math.min(c1, c2);
            union += Math.max(c1, c2);

            // Collect matching pairs (ignore tiny subtrees < 3 nodes)
            if (c1 > 0 && c2 > 0 && sig.size() >= 3) {
                List<NodeInfo> list1 = map1.get(sig);
                List<NodeInfo> list2 = map2.get(sig);
                int limit = Math.min(c1, c2);
                limit = Math.min(limit, Math.min(list1.size(), list2.size()));

                for (int i = 0; i < limit; i++) {
                    AstNode n1 = list1.get(i).node();
                    AstNode n2 = list2.get(i).node();
                    String desc = buildNodeDescription(n1);
                    rawMatches.add(new MatchingSubtree(n1, n2, sig.size(), desc));
                }
            }
        }

        // 4. Filter out descendant matches (keep only the largest unique subtrees)
        List<MatchingSubtree> filteredMatches = filterDescendants(rawMatches);

        // 5. Calculate final score
        int scorePercent = 0;
        BigDecimal similarityDecimal = BigDecimal.ZERO;
        if (union > 0) {
            double sim = (double) intersection / union;
            scorePercent = (int) Math.round(sim * 100.0);
            scorePercent = Math.min(scorePercent, 100);
            similarityDecimal = BigDecimal.valueOf(sim).setScale(4, RoundingMode.HALF_UP);
        }

        long endTime = System.currentTimeMillis();
        log.info("AST-CC Similarity: {}% (Intersection: {}, Union: {}, AST1: {} nodes, AST2: {} nodes) in {} ms",
                scorePercent, intersection, union, infos1.size(), infos2.size(), (endTime - startTime));

        return new AstCCResult(scorePercent, similarityDecimal, intersection, union,
                infos1.size(), infos2.size(), filteredMatches);
    }

    // ==================== Core Algorithm Helpers ====================

    /**
     * Recursively computes subtree size and hash.
     * Formula: hash = node_type_hash + subtree_size * sum(children_hashes)
     */
    private NodeInfo computeSubtreeInfo(AstNode node, List<NodeInfo> infos) {
        long size = 1;
        // ✅ IMPROVED: ordered (non-commutative) hash combine to avoid collisions
        // and to distinguish child reordering. Uses a running combine instead of a
        // commutative sum so that different child orders yield different hashes.
        long hash = (node.getNodeType() != null ? node.getNodeType().hashCode() : 0);
        // Mix size into the hash (FNV-like) so size-1-only leaves still vary by type
        hash = hash * 31L + size;

        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                if (child != null) {
                    NodeInfo childInfo = computeSubtreeInfo(child, infos);
                    size += childInfo.subtreeSize();
                    // Non-commutative combine: order of children matters
                    hash = hash * 31L + childInfo.subtreeHash();
                    hash = hash * 31L + childInfo.subtreeSize();
                }
            }
        }

        // Fold final size back in so two trees with same shape but different sizes differ
        hash = hash * 31L + size;

        NodeInfo info = new NodeInfo(node, hash, size);
        infos.add(info);
        return info;
    }

    private List<NodeInfo> extractSubtreeInfos(AstNode root) {
        List<NodeInfo> infos = new ArrayList<>();
        if (root != null) {
            computeSubtreeInfo(root, infos);
        }
        return infos;
    }

    /**
     * Filters out matches that are descendants of larger matched subtrees.
     * Equivalent to C++ `isDescendant` logic.
     */
    private List<MatchingSubtree> filterDescendants(List<MatchingSubtree> rawMatches) {
        // Sort by size descending so we process largest subtrees first
        rawMatches.sort((a, b) -> Long.compare(b.subtreeSize(), a.subtreeSize()));

        Set<AstNode> consumedOriginal = new HashSet<>();
        Set<AstNode> consumedSuspected = new HashSet<>();
        List<MatchingSubtree> result = new ArrayList<>();

        for (MatchingSubtree match : rawMatches) {
            if (!consumedOriginal.contains(match.originalNode()) && !consumedSuspected.contains(match.suspectedNode())) {
                result.add(match);
                // Mark all descendants as consumed so they won't be reported again
                markDescendants(match.originalNode(), consumedOriginal);
                markDescendants(match.suspectedNode(), consumedSuspected);
            }
        }
        return result;
    }

    private void markDescendants(AstNode node, Set<AstNode> consumed) {
        if (node == null) return;
        consumed.add(node);
        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                markDescendants(child, consumed);
            }
        }
    }

    private int countNodes(AstNode node) {
        if (node == null) return 0;
        int count = 1;
        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                count += countNodes(child);
            }
        }
        return count;
    }

    private String buildNodeDescription(AstNode node) {
        if (node == null) return "Unknown";
        String desc = node.getNodeType() != null ? node.getNodeType() : "Unknown";
        if (node.getNodeValue() != null && !node.getNodeValue().isEmpty()) {
            desc += "(" + node.getNodeValue() + ")";
        }
        return desc;
    }
}