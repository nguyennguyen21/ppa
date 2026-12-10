package makko.dev.application.service.internetcodesearch.port;

import makko.dev.application.service.internetcodesearch.model.ExternalCodeDocument;
import makko.dev.application.service.internetcodesearch.model.ExternalSearchResult;

import java.util.Optional;

/**
 * Tai noi dung ma nguon tu ket qua tim kiem (URL/repo API da xac thuc).
 */
public interface ExternalCodeFetcher {
    Optional<ExternalCodeDocument> fetch(ExternalSearchResult result);
}
