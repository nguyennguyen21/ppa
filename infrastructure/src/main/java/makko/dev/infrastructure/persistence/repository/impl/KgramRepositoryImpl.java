package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.repository.KgramRepository;
import makko.dev.infrastructure.persistence.repository.KgramJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class KgramRepositoryImpl implements KgramRepository {

    private final KgramJpaRepository jpa;

    public KgramRepositoryImpl(KgramJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void saveIfAbsent(String kgramHash, String kgramValue, int kgramSize) {
        if (kgramHash == null || kgramHash.isBlank()) return;
        jpa.insertIgnore(kgramHash, kgramValue, kgramSize);
    }

    @Override
    public void saveAllIfAbsent(List<KgramEntry> entries) {
        if (entries == null || entries.isEmpty()) return;
        // de-duplicate inside the batch before touching the database
        Map<String, KgramEntry> unique = new LinkedHashMap<>();
        for (KgramEntry entry : entries) {
            if (entry == null || entry.hash() == null || entry.hash().isBlank()) continue;
            unique.putIfAbsent(entry.hash(), entry);
        }
        for (KgramEntry entry : unique.values()) {
            jpa.insertIgnore(entry.hash(), entry.value(), entry.size());
        }
    }
}
