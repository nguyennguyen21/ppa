package makko.dev.application.dto.response;

import makko.dev.application.support.ExamFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests cho {@link PageResponse} — metadata phan trang cua endpoint
 * {@code GET /api/v1/actors/page}.
 *
 * <p>Du lieu test la 10 bai C++ cua De 2 + De 3 (5 bai moi de), dung lam danh
 * sach phan tu de kiem tra trang dau, trang cuoi, trang rong va cac moc
 * {@code hasNext}.</p>
 */
class PageResponseTest {

    private static final List<ExamFixture.Problem> TEN_PROBLEMS = ExamFixture.all();

    @Test
    @DisplayName("Trang dau tien: lay dung size phan tu va con trang sau")
    void of_firstPage() {
        List<ExamFixture.Problem> items = TEN_PROBLEMS.subList(0, 3);

        PageResponse<ExamFixture.Problem> page = PageResponse.of(items, 0, 3, 10);

        assertThat(page.items()).hasSize(3);
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(3);
        assertThat(page.totalItems()).isEqualTo(10);
        assertThat(page.totalPages()).isEqualTo(4);
        assertThat(page.hasNext()).isTrue();
    }

    @Test
    @DisplayName("Trang cuoi cung: phan du va khong con trang sau")
    void of_lastPage() {
        List<ExamFixture.Problem> items = TEN_PROBLEMS.subList(9, 10);

        PageResponse<ExamFixture.Problem> page = PageResponse.of(items, 3, 3, 10);

        assertThat(page.items()).hasSize(1);
        assertThat(page.totalPages()).isEqualTo(4);
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    @DisplayName("Trang vuot qua tong so ban ghi: rong, khong con trang sau")
    void of_outOfRangePage() {
        PageResponse<ExamFixture.Problem> page = PageResponse.of(List.of(), 5, 3, 10);

        assertThat(page.items()).isEmpty();
        assertThat(page.totalPages()).isEqualTo(4);
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    @DisplayName("Khong co ban ghi nao: totalPages = 0")
    void of_empty() {
        PageResponse<ExamFixture.Problem> page = PageResponse.of(List.of(), 0, 20, 0);

        assertThat(page.items()).isEmpty();
        assertThat(page.totalItems()).isZero();
        assertThat(page.totalPages()).isZero();
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    @DisplayName("Tong so ban ghi chia het cho size: trang cuoi hasNext = false")
    void of_exactMultiple() {
        PageResponse<ExamFixture.Problem> page = PageResponse.of(TEN_PROBLEMS.subList(5, 10), 1, 5, 10);

        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    @DisplayName("size <= 0 duoc chuan hoa thanh 1")
    void of_nonPositiveSize_fallsBackToOne() {
        PageResponse<ExamFixture.Problem> page = PageResponse.of(List.of(TEN_PROBLEMS.get(0)), 0, 0, 10);

        assertThat(page.size()).isEqualTo(1);
        assertThat(page.totalPages()).isEqualTo(10);
        assertThat(page.hasNext()).isTrue();
    }

    @Test
    @DisplayName("totalPages lam tron len voi tong khong chia het")
    void of_totalPagesRoundsUp() {
        PageResponse<ExamFixture.Problem> page = PageResponse.of(TEN_PROBLEMS.subList(0, 4), 0, 4, 10);

        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.hasNext()).isTrue();
    }

    @Test
    @DisplayName("Moc hasNext chinh xac o trang cuoi cung")
    void of_hasNextBoundary() {
        PageResponse<ExamFixture.Problem> page = PageResponse.of(TEN_PROBLEMS.subList(5, 10), 1, 5, 10);

        assertThat(page.hasNext()).isFalse();
        assertThat(PageResponse.of(TEN_PROBLEMS.subList(0, 5), 0, 5, 10).hasNext()).isTrue();
    }

    @Test
    @DisplayName("5 bai De 2 chia trang 2 phan tu: trang 0 va trang 2")
    void of_de02Problems() {
        List<ExamFixture.Problem> de02 = ExamFixture.de02();

        PageResponse<ExamFixture.Problem> first = PageResponse.of(de02.subList(0, 2), 0, 2, de02.size());
        PageResponse<ExamFixture.Problem> last = PageResponse.of(de02.subList(4, 5), 2, 2, de02.size());

        assertThat(first.items()).extracting(ExamFixture.Problem::fileName)
                .containsExactly("cau1_push.cpp", "cau2_symmetric_center.cpp");
        assertThat(first.totalPages()).isEqualTo(3);
        assertThat(last.items()).extracting(ExamFixture.Problem::fileName)
                .containsExactly("cau5_is_sort_stable.cpp");
        assertThat(last.hasNext()).isFalse();
    }
}
