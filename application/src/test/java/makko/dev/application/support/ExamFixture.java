package makko.dev.application.support;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Nap 10 bai giai C++ cua De 2 va De 3 (TH4) lam du lieu test.
 *
 * <p>Moi bai la mot file hoan chinh (co ham theo de bai va {@code main}
 * in ra vi du trong de). Test dung chinh noi dung nay lam du lieu cho
 * cache, phan trang, job, batch highlight va SSE.</p>
 */
public final class ExamFixture {

    /** Mot bai thi da nap tu classpath. */
    public record Problem(String id,
                          String assignmentId,
                          String fileName,
                          String title,
                          String code) {

        /** So dong cua source (tinh ca dong trong, ho tro CRLF/LF). */
        public int lineCount() {
            return code.split("\\r?\\n", -1).length;
        }
    }

    private static final Map<String, Problem> PROBLEMS = load();
    private static final List<String> DE02_IDS =
            List.of("de02-c1", "de02-c2", "de02-c3", "de02-c4", "de02-c5");
    private static final List<String> DE03_IDS =
            List.of("de03-c1", "de03-c2", "de03-c3", "de03-c4", "de03-c5");

    private ExamFixture() {
    }

    private static Map<String, Problem> load() {
        Map<String, Problem> map = new LinkedHashMap<>();
        add(map, "de02-c1", "DE_02", "cau1_push.cpp",
                "De 2 Cau 1 - Push vao Stack (DSLK)", "exam/de02/cau1_push.cpp");
        add(map, "de02-c2", "DE_02", "cau2_symmetric_center.cpp",
                "De 2 Cau 2 - Kiem tra mang doi xung quanh trung diem", "exam/de02/cau2_symmetric_center.cpp");
        add(map, "de02-c3", "DE_02", "cau3_merge_sorted_arrays.cpp",
                "De 2 Cau 3 - Tron hai mang da sap xep", "exam/de02/cau3_merge_sorted_arrays.cpp");
        add(map, "de02-c4", "DE_02", "cau4_has_cycle.cpp",
                "De 2 Cau 4 - Kiem tra chu trinh DSLK (Floyd)", "exam/de02/cau4_has_cycle.cpp");
        add(map, "de02-c5", "DE_02", "cau5_is_sort_stable.cpp",
                "De 2 Cau 5 - Kiem tra tinh on dinh cua thuat toan sap xep", "exam/de02/cau5_is_sort_stable.cpp");
        add(map, "de03-c1", "DE_03", "cau1_binary_search.cpp",
                "De 3 Cau 1 - Tim kiem nhi phan", "exam/de03/cau1_binary_search.cpp");
        add(map, "de03-c2", "DE_03", "cau2_count_occurrences.cpp",
                "De 3 Cau 2 - Dem so lan xuat hien trong DSLK", "exam/de03/cau2_count_occurrences.cpp");
        add(map, "de03-c3", "DE_03", "cau3_infix_to_postfix.cpp",
                "De 3 Cau 3 - Chuyen trung to sang hau to", "exam/de03/cau3_infix_to_postfix.cpp");
        add(map, "de03-c4", "DE_03", "cau4_are_rows_uniform.cpp",
                "De 3 Cau 4 - Kiem tra cac hang ma tran cung tap gia tri", "exam/de03/cau4_are_rows_uniform.cpp");
        add(map, "de03-c5", "DE_03", "cau5_multi_level_queue.cpp",
                "De 3 Cau 5 - Hang doi da muc uu tien", "exam/de03/cau5_multi_level_queue.cpp");
        return Collections.unmodifiableMap(map);
    }

    private static void add(Map<String, Problem> map,
                            String id,
                            String assignmentId,
                            String fileName,
                            String title,
                            String resource) {
        map.put(id, new Problem(id, assignmentId, fileName, title, read(resource)));
    }

    private static String read(String resource) {
        try (InputStream in = ExamFixture.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing test resource: " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read test resource: " + resource, e);
        }
    }

    /** Lay mot bai theo id; nem loi neu id khong ton tai. */
    public static Problem get(String id) {
        Problem problem = PROBLEMS.get(id);
        if (problem == null) {
            throw new IllegalArgumentException("Unknown exam problem: " + id);
        }
        return problem;
    }

    /** 5 bai De 2 theo dung thu tu cau 1..5. */
    public static List<Problem> de02() {
        return byIds(DE02_IDS);
    }

    /** 5 bai De 3 theo dung thu tu cau 1..5. */
    public static List<Problem> de03() {
        return byIds(DE03_IDS);
    }

    /** Ca 10 bai, De 2 truoc De 3. */
    public static List<Problem> all() {
        return byIds(concat(DE02_IDS, DE03_IDS));
    }

    private static List<Problem> byIds(List<String> ids) {
        List<Problem> list = new ArrayList<>(ids.size());
        for (String id : ids) {
            list.add(get(id));
        }
        return Collections.unmodifiableList(list);
    }

    private static List<String> concat(List<String> first, List<String> second) {
        List<String> merged = new ArrayList<>(first.size() + second.size());
        merged.addAll(first);
        merged.addAll(second);
        return merged;
    }
}
