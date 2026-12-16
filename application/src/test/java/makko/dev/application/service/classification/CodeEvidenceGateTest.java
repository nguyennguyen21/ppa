package makko.dev.application.service.classification;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests cho {@link CodeEvidenceGate}: cổng chặn kết luận AI/human khi code
 * chỉ là mảnh hàm (không có điểm vào chương trình).
 *
 * <p>Dữ liệu mẫu lấy từ các dạng đã gặp thật: PPA (đầy đủ, có main), LeetCode
 * (chỉ class Solution), mảnh Gemini (chỉ thân hàm), AI thật (đầy đủ).</p>
 */
class CodeEvidenceGateTest {

    private static final String CPP_FULL = """
            #include <bits/stdc++.h>
            using namespace std;

            int main() {
                int n; cin >> n;
                cout << n << "\\n";
                return 0;
            }
            """;

    private static final String CPP_VOID_MAIN = """
            #include <stdio.h>
            void main(void) {
                printf("hello");
            }
            """;

    private static final String CPP_FRAGMENT = """
            vector<int> twoSum(vector<int>& nums, int target) {
                unordered_map<int, int> seen;
                for (int i = 0;; ++i) {
                    int need = target - nums[i];
                    if (seen.contains(need)) return {seen[need], i};
                    seen[nums[i]] = i;
                }
            }
            """;

    private static final String LEETCODE_SOLUTION = """
            class Solution {
            public:
                int f(vector<int>& a) { return (int) a.size(); }
            };
            """;

    private static final String JAVA_FULL = """
            public class Main {
                public static void main(String[] args) {
                    System.out.println("hi");
                }
            }
            """;

    private static final String JAVA_FRAGMENT = """
            public int sum(int[] a) {
                int s = 0;
                for (int x : a) s += x;
                return s;
            }
            """;

    private static final String CS_FULL = """
            using System;
            class Program {
                static void Main(string[] args) { Console.WriteLine("hi"); }
            }
            """;

    private static final String GO_FULL = """
            package main
            import "fmt"
            func main() { fmt.Println("hi") }
            """;

    private static final String RUST_FULL = """
            fn main() {
                println!("hi");
            }
            """;

    @AfterEach
    void restoreProperty() {
        System.clearProperty(CodeEvidenceGate.ENABLE_PROPERTY);
    }

    @Test
    @DisplayName("C++ đầy đủ có main thì đủ bằng chứng")
    void cppFullIsComplete() {
        assertThat(CodeEvidenceGate.isCompleteProgram(CPP_FULL, "cpp")).isTrue();
        assertThat(CodeEvidenceGate.isCompleteProgram(CPP_VOID_MAIN, "c")).isTrue();
    }

    @Test
    @DisplayName("Mảnh hàm C++ và class Solution bị coi là chưa đủ bằng chứng")
    void cppFragmentsAreNotComplete() {
        assertThat(CodeEvidenceGate.isCompleteProgram(CPP_FRAGMENT, "cpp")).isFalse();
        assertThat(CodeEvidenceGate.isCompleteProgram(LEETCODE_SOLUTION, "cpp")).isFalse();
        assertThat(CodeEvidenceGate.shouldAbstain(CPP_FRAGMENT, "cpp")).isTrue();
        assertThat(CodeEvidenceGate.shouldAbstain(LEETCODE_SOLUTION, "cpp")).isTrue();
    }

    @Test
    @DisplayName("Nhận đúng tên ngôn ngữ dạng C++/CPP/c++/text/x-c++src")
    void cppLanguageAliases() {
        for (String lang : new String[]{"cpp", "C++", "CPP", "c++", "text/x-c++src"}) {
            assertThat(CodeEvidenceGate.isCompleteProgram(CPP_FULL, lang))
                    .as("ngôn ngữ %s", lang).isTrue();
            assertThat(CodeEvidenceGate.isCompleteProgram(CPP_FRAGMENT, lang))
                    .as("ngôn ngữ %s", lang).isFalse();
        }
    }

    @Test
    @DisplayName("Java, C#, Go, Rust dùng đúng mẫu điểm vào của từng ngôn ngữ")
    void otherLanguages() {
        assertThat(CodeEvidenceGate.isCompleteProgram(JAVA_FULL, "java")).isTrue();
        assertThat(CodeEvidenceGate.isCompleteProgram(JAVA_FRAGMENT, "java")).isFalse();
        assertThat(CodeEvidenceGate.isCompleteProgram(CS_FULL, "csharp")).isTrue();
        assertThat(CodeEvidenceGate.isCompleteProgram(GO_FULL, "go")).isTrue();
        assertThat(CodeEvidenceGate.isCompleteProgram(RUST_FULL, "rust")).isTrue();
    }

    @Test
    @DisplayName("Python/JS không áp dụng quy tắc main nên không bị chặn")
    void scriptingLanguagesAreNotBlocked() {
        assertThat(CodeEvidenceGate.isCompleteProgram("print('hi')", "python")).isTrue();
        assertThat(CodeEvidenceGate.isCompleteProgram("console.log(1)", "javascript")).isTrue();
        assertThat(CodeEvidenceGate.shouldAbstain("print('hi')", "python")).isFalse();
    }

    @Test
    @DisplayName("Thiếu nội dung code thì không chặn (giữ hành vi cũ)")
    void missingContentDoesNotAbstain() {
        assertThat(CodeEvidenceGate.isCompleteProgram(null, "cpp")).isFalse();
        assertThat(CodeEvidenceGate.isCompleteProgram("   ", "cpp")).isFalse();
        assertThat(CodeEvidenceGate.shouldAbstain(null, "cpp")).isFalse();
        assertThat(CodeEvidenceGate.shouldAbstain("", "cpp")).isFalse();
        assertThat(CodeEvidenceGate.shouldAbstain("   ", "cpp")).isFalse();
    }

    @Test
    @DisplayName("Không rõ ngôn ngữ thì không chặn")
    void unknownLanguageDoesNotAbstain() {
        assertThat(CodeEvidenceGate.isCompleteProgram(CPP_FRAGMENT, null)).isTrue();
        assertThat(CodeEvidenceGate.shouldAbstain(CPP_FRAGMENT, null)).isFalse();
    }

    @Test
    @DisplayName("Cổng mặc định bật, tắt được bằng system property")
    void enabledByDefaultAndCanBeDisabled() {
        System.clearProperty(CodeEvidenceGate.ENABLE_PROPERTY);
        assertThat(CodeEvidenceGate.isEnabled()).isTrue();

        System.setProperty(CodeEvidenceGate.ENABLE_PROPERTY, "false");
        assertThat(CodeEvidenceGate.isEnabled()).isFalse();

        System.setProperty(CodeEvidenceGate.ENABLE_PROPERTY, "true");
        assertThat(CodeEvidenceGate.isEnabled()).isTrue();
    }
}
