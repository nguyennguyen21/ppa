import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.application.service.classification.CodeEvidenceGate;

import java.io.*;
import java.nio.charset.StandardCharsets;

/**
 * Chay dung CodeEvidenceGate (lop se dung o production) tren du lieu that,
 * de xac nhan ti le "chua du bang chung" tung tap.
 *
 * Dung: java GateAudit <dir codenet_cpp>
 */
public class GateAudit {

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        System.out.printf("gate enabled=%s%n", CodeEvidenceGate.isEnabled());
        audit("PPA clean", new File(dir, "clean/raw_clean.jsonl"));
        audit("HF (AI that + human)", new File(dir, "clean/hf_raw.jsonl"));
        audit("LeetCode", new File(dir, "out/leetcode_raw.jsonl"));
        audit("CodeNet", new File(dir, "out/codenet_cpp_raw.jsonl"));
        audit("course (AI+SV)", new File(dir, "course/course_full_cpp.jsonl"));
        audit("gemini fragments", new File(dir, "course/course_frag_cpp.jsonl"));
    }

    static void audit(String name, File f) throws IOException {
        ObjectMapper om = new ObjectMapper();
        int n = 0, blocked = 0;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                JsonNode node = om.readTree(line);
                n++;
                if (!CodeEvidenceGate.isCompleteProgram(
                        node.path("code").asText(null),
                        node.path("language").asText(null))) {
                    blocked++;
                }
            }
        }
        System.out.printf("  %-26s n=%5d  chan=%5d (%.1f%%)%n",
                name, n, blocked, n == 0 ? 0 : 100.0 * blocked / n);
    }
}
