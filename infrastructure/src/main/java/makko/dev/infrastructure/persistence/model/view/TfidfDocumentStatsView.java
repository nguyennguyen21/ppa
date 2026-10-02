package makko.dev.infrastructure.persistence.model.view;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;

@Entity
@Immutable
@Table(name = "v_tfidf_document_stats")
@Getter
@Setter
@NoArgsConstructor
public class TfidfDocumentStatsView {

    @Id
    @Column(name = "term_short")
    private String termShort;

    @Column(name = "document_frequency")
    private Long documentFrequency;

    @Column(name = "total_documents")
    private Long totalDocuments;

    @Column(name = "idf_value")
    private BigDecimal idfValue;
}