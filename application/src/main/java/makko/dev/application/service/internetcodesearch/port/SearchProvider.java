package makko.dev.application.service.internetcodesearch.port;

import makko.dev.application.service.internetcodesearch.model.ExternalSearchResult;

import java.util.List;

/**
 * Cong tim kiem ma nguon ben ngoai (GitHub/GitLab/StackExchange...).
 * Moi provider tra ve danh sach ket qua chua co noi dung file.
 */
public interface SearchProvider {

    String getProviderName();

    boolean isEnabled();

    List<ExternalSearchResult> search(String query, String language, int limit);
}
