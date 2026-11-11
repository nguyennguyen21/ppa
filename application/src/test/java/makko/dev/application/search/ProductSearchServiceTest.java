package makko.dev.application.search;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProductSearchServiceTest {

    @Test
    void search_khi_AI_tra_bo_loc_thi_dung_bo_loc() {
        FakeAiSearchClient fake = new FakeAiSearchClient();
        fake.setNext(Optional.of(new SearchFilter("giay", 2_000_000.0, List.of())));
        ProductSearchService service = new ProductSearchService(fake, true);
        assertEquals(List.of("ket qua theo bo loc: giay"), service.search("giay chay bo duoi 2 trieu"));
    }

    @Test
    void search_khi_AI_loi_thi_tim_theo_tu_khoa() {
        FakeAiSearchClient fake = new FakeAiSearchClient();
        fake.setNext(Optional.empty());
        ProductSearchService service = new ProductSearchService(fake, true);
        assertEquals(List.of("ket qua theo tu khoa: giay chay bo"), service.search("giay chay bo"));
    }

    @Test
    void search_khi_tat_AI_chi_tim_tu_khoa() {
        FakeAiSearchClient fake = new FakeAiSearchClient();
        fake.setNext(Optional.of(new SearchFilter("giay", 2_000_000.0, List.of())));
        ProductSearchService service = new ProductSearchService(fake, false);
        assertEquals(List.of("ket qua theo tu khoa: giay chay bo"), service.search("giay chay bo"));
    }
}