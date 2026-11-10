package makko.dev.domain.repository;

import java.util.List;

/**
 * Port for the normalized {@code kgram} dictionary.
 *
 * <p>The dictionary stores one row per distinct k-gram (hash -> text/size).
 * {@code kgram_index} references it through a foreign key, therefore every
 * indexed hash must exist here first.</p>
 */
public interface KgramRepository {

    /** A single dictionary entry (hash, decoded text, k size). */
    record KgramEntry(String hash, String value, int size) {}

    /** Insert the entry if its hash is not present yet (idempotent). */
    void saveIfAbsent(String kgramHash, String kgramValue, int kgramSize);

    /** Batch variant of {@link #saveIfAbsent(String, String, int)}. */
    void saveAllIfAbsent(List<KgramEntry> entries);
}
