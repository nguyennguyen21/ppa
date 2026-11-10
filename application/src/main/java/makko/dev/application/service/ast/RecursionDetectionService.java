package makko.dev.application.service.ast;

import makko.dev.application.dto.PseudoAstNodeDto;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ✅ RECURSION DETECTION SERVICE
 *
 * Phân tích cây Pseudo-AST để:
 * 1. Dựng CALL GRAPH (hàm nào gọi hàm nào).
 * 2. Phát hiện ĐỆ QUY TRỰC TIẾP (hàm tự gọi chính nó).
 * 3. Phát hiện ĐỆ QUY TƯƠNG HỖ (A gọi B, B gọi A) bằng DFS Cycle Detection.
 */
@Service
public class RecursionDetectionService {

    public record RecursionResult(
            boolean recursive,
            String recursionType,          // DIRECT | MUTUAL | DIRECT+MUTUAL | NONE
            List<String> recursiveFunctions,
            List<List<String>> cycles,
            Map<String, List<String>> callGraph
    ) {
        public String summarize() {
            if (!recursive) return "recursion=NONE";
            return "recursion=" + recursionType
                    + "; recursiveFunctions=" + recursiveFunctions
                    + "; cycles=" + cycles;
        }
    }

    /**
     * Phân tích đệ quy từ gốc cây Pseudo-AST.
     */
    public RecursionResult detect(PseudoAstNodeDto root) {
        Map<String, List<String>> graph = new LinkedHashMap<>();
        collectCallGraph(root, null, graph);

        // 1. Đệ quy trực tiếp: hàm gọi chính nó
        Set<String> direct = new LinkedHashSet<>();
        for (Map.Entry<String, List<String>> e : graph.entrySet()) {
            if (e.getValue().contains(e.getKey())) direct.add(e.getKey());
        }

        // 2. Chu trình (direct + mutual) bằng DFS
        List<List<String>> cycles = findCycles(graph);

        Set<String> recursiveFunctions = new LinkedHashSet<>(direct);
        for (List<String> cycle : cycles) recursiveFunctions.addAll(cycle);

        boolean hasDirect = !direct.isEmpty();
        boolean hasMutual = cycles.stream().anyMatch(c -> c.size() > 1);
        String type = hasDirect && hasMutual ? "DIRECT+MUTUAL"
                : hasDirect ? "DIRECT"
                : hasMutual ? "MUTUAL"
                : "NONE";

        return new RecursionResult(
                !recursiveFunctions.isEmpty(),
                type,
                List.copyOf(recursiveFunctions),
                cycles,
                graph);
    }

    /**
     * Duyệt cây để dựng call graph: functionName -> [danh sách hàm được gọi].
     */
    private void collectCallGraph(PseudoAstNodeDto node, String currentFunction, Map<String, List<String>> graph) {
        if (node == null) return;
        String fn = currentFunction;

        switch (node.getNodeType()) {
            case ScopeAwarePseudoAstBuilderService.T_FUNCTION -> {
                fn = node.getNodeValue();
                graph.computeIfAbsent(fn, k -> new ArrayList<>());
            }
            case ScopeAwarePseudoAstBuilderService.T_CALL, ScopeAwarePseudoAstBuilderService.T_REC_CALL -> {
                if (fn != null) {
                    List<String> callees = graph.computeIfAbsent(fn, k -> new ArrayList<>());
                    if (!callees.contains(node.getNodeValue())) callees.add(node.getNodeValue());
                }
            }
            default -> { }
        }

        for (PseudoAstNodeDto child : node.getChildren()) {
            collectCallGraph(child, fn, graph);
        }
    }

    /**
     * DFS phát hiện mọi chu trình trong call graph.
     */
    private List<List<String>> findCycles(Map<String, List<String>> graph) {
        List<List<String>> cycles = new ArrayList<>();
        Map<String, Integer> state = new HashMap<>(); // 0: chưa thăm, 1: đang trong stack, 2: xong
        Deque<String> stack = new ArrayDeque<>();

        for (String node : graph.keySet()) {
            if (state.getOrDefault(node, 0) == 0) {
                dfs(node, graph, state, stack, cycles);
            }
        }
        return cycles;
    }

    private void dfs(String u, Map<String, List<String>> graph, Map<String, Integer> state,
                     Deque<String> stack, List<List<String>> cycles) {
        state.put(u, 1);
        stack.push(u);

        for (String v : graph.getOrDefault(u, List.of())) {
            if (!graph.containsKey(v)) continue; // bỏ qua hàm thư viện (không có định nghĩa)
            int st = state.getOrDefault(v, 0);
            if (st == 0) {
                dfs(v, graph, state, stack, cycles);
            } else if (st == 1) {
                // Tìm thấy chu trình: trích đoạn từ v ... u trong stack
                List<String> ordered = new ArrayList<>(stack);
                Collections.reverse(ordered);
                int idx = ordered.indexOf(v);
                if (idx >= 0) {
                    List<String> cycle = new ArrayList<>(ordered.subList(idx, ordered.size()));
                    if (!cycles.contains(cycle)) cycles.add(cycle);
                }
            }
        }

        stack.pop();
        state.put(u, 2);
    }
}