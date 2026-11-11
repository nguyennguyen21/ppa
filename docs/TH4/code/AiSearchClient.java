package makko.dev.lab.cr01;

import java.util.Optional;

public interface AiSearchClient {
    /**
     * Chuyen cau tu nhien thanh bo loc co cau truc.
     * Tra ve Optional.empty() neu AI loi/timeout/khong hop le.
     */
    Optional<SearchFilter> parse(String naturalQuery);
}