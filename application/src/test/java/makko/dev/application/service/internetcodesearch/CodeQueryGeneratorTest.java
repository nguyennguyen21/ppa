package makko.dev.application.service.internetcodesearch;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Query sinh ra phai khop duoc code that: khong boc ngoac kep, khong lay comment,
 * va khong nhoi qua nhieu identifier (cac engine deu AND cac tu).
 */
class CodeQueryGeneratorTest {

    private final CodeQueryGenerator generator = new CodeQueryGenerator();

    @Test
    void exactQueryHasNoQuotesAndNoCommentText() {
        String code = String.join("\n",
                "// ham nay tinh trung binh cong cua mang so nguyen rat dai dong",
                "/* khoi comment cung rat dai de chac chan khong bi chon lam query */",
                "double averageOfArray(const vector<int>& numbers) {",
                "    double total = accumulate(numbers.begin(), numbers.end(), 0.0);",
                "    return total / numbers.size();",
                "}");

        List<String> queries = generator.generate(code, "C++", "unknown", 4);

        assertThat(queries).isNotEmpty();
        assertThat(queries).allSatisfy(q -> assertThat(q).doesNotContain("\""));
        assertThat(queries).allSatisfy(q -> assertThat(q).doesNotContain("ham nay tinh trung binh"));
        assertThat(queries).anySatisfy(q -> assertThat(q).contains("accumulate"));
    }

    @Test
    void tokenQueryKeepsAtMostFourDistinctiveIdentifiers() {
        String code = "int computeStudentScore(int attendanceWeight, int examWeight) { "
                + "int attendancePart = attendanceWeight; int examPart = examWeight; "
                + "return attendancePart + examPart; }";

        List<String> queries = generator.generate(code, "java", null, 4);
        String tokenQuery = queries.stream().filter(q -> q.contains("language:Java")).findFirst().orElse(null);

        assertThat(tokenQuery).isNotNull();
        String ids = tokenQuery.replace("language:Java", "").trim();
        assertThat(ids.split("\\s+")).hasSizeLessThanOrEqualTo(4);
        assertThat(ids).doesNotContain("int ").doesNotContain("return");
        // ten dai nhat duoc uu tien
        assertThat(ids).contains("attendanceWeight");
    }

    @Test
    void pythonHashCommentIsNotUsedAsQuery() {
        String code = String.join("\n",
                "# xoa comment nay khong duoc lot vao query tim kiem code tren mang",
                "def tinh_tong_binh_phuong(danh_sach_so_nguyen):",
                "    return sum(x * x for x in danh_sach_so_nguyen)");

        List<String> queries = generator.generate(code, "python", null, 3);

        assertThat(queries).isNotEmpty();
        assertThat(queries).allSatisfy(q -> assertThat(q).doesNotContain("xoa comment nay"));
    }

    @Test
    void respectsMaxQueries() {
        String code = "int binarySearchOnSortedArray(int arr[], int n, int key) { "
                + "int left = 0; int right = n - 1; return -1; }";

        assertThat(generator.generate(code, "C", "binary_search", 2)).hasSizeLessThanOrEqualTo(2);
    }
}
