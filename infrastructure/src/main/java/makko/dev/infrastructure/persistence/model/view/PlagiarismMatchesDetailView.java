package makko.dev.infrastructure.persistence.model.view;

import  makko.dev.infrastructure.persistence.converter.MethodTypeConverter;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.enums.Severity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;

@Entity
@Immutable
@Table(name = "v_plagiarism_matches_detail")
@Getter
@Setter
@NoArgsConstructor
public class PlagiarismMatchesDetailView {

    @Id
    @Column(name = "plagiarism_matches_id")
    private Integer plagiarismMatchesId;

    @Column(name = "student_first", length = 200)
    private String studentFirst;

    @Column(name = "lang_first", length = 50)
    private String langFirst;

    @Column(name = "student_second", length = 200)
    private String studentSecond;

    @Column(name = "lang_second", length = 50)
    private String langSecond;

    @Column(name = "similarity_percentage", precision = 5, scale = 2)
    private BigDecimal similarityPercentage;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity_level")
    private Severity severityLevel;

    @Column(name = "is_reviewed")
    private Boolean isReviewed;

    @Convert(converter = MethodTypeConverter.class)
    @Column(name = "method_type")
    private MethodType methodType;

    @Column(name = "method_score", precision = 5, scale = 4)
    private BigDecimal methodScore;
}