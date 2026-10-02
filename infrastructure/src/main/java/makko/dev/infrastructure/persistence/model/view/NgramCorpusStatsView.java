package makko.dev.infrastructure.persistence.model.view;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "v_ngram_corpus_stats")
@IdClass(NgramCorpusStatsView.NgramCorpusStatsId.class)
@Getter
@Setter
@NoArgsConstructor
public class NgramCorpusStatsView {

    @Id
    @Column(name = "ngram_short")
    private String ngramShort;

    @Id
    @Column(name = "ngram_size")
    private Integer ngramSize;

    @Column(name = "total_occurrences")
    private Long totalOccurrences;

    @Column(name = "document_frequency")
    private Long documentFrequency;

    @Column(name = "total_documents")
    private Long totalDocuments;

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
    public static class NgramCorpusStatsId implements java.io.Serializable {
        private String ngramShort;
        private Integer ngramSize;
    }
}