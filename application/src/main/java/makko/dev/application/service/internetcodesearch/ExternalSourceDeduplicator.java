package makko.dev.application.service.internetcodesearch;

import makko.dev.application.service.internetcodesearch.model.ExternalSearchResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loai ket qua trung lap giua cac provider/lan tim.
 */
@Service
public class ExternalSourceDeduplicator {

    public List<ExternalSearchResult> deduplicate(List<ExternalSearchResult> results) {
        Map<String, ExternalSearchResult> map = new LinkedHashMap<>();
        if (results == null) return List.of();
        for (ExternalSearchResult r : results) {
            if (r == null) continue;
            String key = r.dedupKey();
            if (key == null || key.isBlank()) continue;
            // giu ket qua dau tien (uu tien provider truoc)
            map.putIfAbsent(key, r);
        }
        return new ArrayList<>(map.values());
    }
}
