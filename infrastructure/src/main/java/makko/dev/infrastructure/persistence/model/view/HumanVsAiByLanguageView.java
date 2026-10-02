package makko.dev.infrastructure.persistence.model.view;

import makko.dev.domain.enums.ActorType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;

@Entity
@Immutable
@Table(name = "v_human_vs_ai_by_language")
@IdClass(HumanVsAiByLanguageView.HumanVsAiId.class)
@Getter
@Setter
@NoArgsConstructor
public class HumanVsAiByLanguageView {

    @Id
    @Column(name = "language", length = 50)
    private String language;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type")
    private ActorType actorType;

    @Column(name = "snippet_count")
    private Long snippetCount;

    @Column(name = "avg_complexity")
    private BigDecimal avgComplexity;

    @Column(name = "avg_naming_consistency", precision = 5, scale = 4)
    private BigDecimal avgNamingConsistency;

    @Column(name = "avg_comment_ratio", precision = 5, scale = 4)
    private BigDecimal avgCommentRatio;

    @Column(name = "avg_unique_identifiers")
    private BigDecimal avgUniqueIdentifiers;

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
    public static class HumanVsAiId implements java.io.Serializable {
        private String language;
        private ActorType actorType;
    }
}