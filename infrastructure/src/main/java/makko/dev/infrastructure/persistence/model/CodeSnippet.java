package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.DetectionMethod;
import makko.dev.domain.enums.SnippetStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "code_snippets", indexes = {
        @Index(name = "idx_snippets_created", columnList = "created_at DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeSnippet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "code_id")
    private Integer codeId;

    @Column(name = "language", nullable = false, length = 50)
    private String language;

    @Column(name = "language_version", length = 20)
    private String languageVersion;

    @Column(name = "detected_language", length = 50)
    private String detectedLanguage;

    @Column(name = "language_confidence", precision = 5, scale = 4)
    private BigDecimal languageConfidence;

    @Enumerated(EnumType.STRING)
    @Column(name = "detection_method", columnDefinition = "ENUM('extension','content','header','manual')")
    private DetectionMethod detectionMethod;

    // language_family is normalized into the `language` table (fk_snippet_language)
    // and exposed through a read-only relation instead of a duplicated column.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "language", referencedColumnName = "language_code",
            insertable = false, updatable = false)
    private Language languageRef;

    @Column(name = "student_name", length = 200)
    private String studentName;

    @Column(name = "algorithm_name", length = 200)
    private String algorithmName;

    @Column(name = "algorithm_type", length = 100)
    private String algorithmType;

    @Column(name = "problem_name", length = 200)
    private String problemName;

    @Column(name = "digest", length = 128)
    private String digest;

    @Column(name = "inserted_at")
    private LocalDateTime insertedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private Actor actor;

    @Column(name = "file_path", columnDefinition = "TEXT")
    private String filePath;

    @Column(name = "file_name", length = 500)
    private String fileName;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "raw_content", columnDefinition = "LONGTEXT")
    private String rawContent;

    @Column(name = "normalized_content", columnDefinition = "LONGTEXT")
    private String normalizedContent;

    @Column(name = "submission_batch", length = 100)
    private String submissionBatch;

    @Column(name = "assignment_id", length = 100)
    private String assignmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", columnDefinition = "ENUM('pending','processed','failed','skipped')")
    private SnippetStatus status;

    @Column(name = "processing_notes", columnDefinition = "TEXT")
    private String processingNotes;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // --- Bidirectional relationships ---

    @OneToMany(mappedBy = "codeSnippet", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    @Builder.Default
    private List<CodeSnippetToken> tokens = new ArrayList<>();

    @OneToMany(mappedBy = "codeSnippet", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    @Builder.Default
    private List<AstAnalysis> astAnalyses = new ArrayList<>();

    @OneToMany(mappedBy = "codeSnippet", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    @Builder.Default
    private List<CodeAdvancedMetrics> advancedMetrics = new ArrayList<>();

    @OneToOne(mappedBy = "codeSnippet", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    private CodeFeatureMetrics featureMetrics;

    @OneToMany(mappedBy = "codeSnippet", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    @Builder.Default
    private List<CodeOriginClassification> originClassifications = new ArrayList<>();

    @OneToMany(mappedBy = "codeSnippet", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    @Builder.Default
    private List<KgramIndex> kgramIndices = new ArrayList<>();

    @OneToMany(mappedBy = "codeSnippet", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    @Builder.Default
    private List<TfidfVector> tfidfVectors = new ArrayList<>();

    @OneToMany(mappedBy = "codeSnippet", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    @Builder.Default
    private List<NgramData> ngramDataList = new ArrayList<>();

    @OneToMany(mappedBy = "codeSnippet", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ProcessingQueue> processingQueues = new ArrayList<>();

    @OneToMany(mappedBy = "firstSnippet", fetch = FetchType.LAZY)
    @Builder.Default
    private List<MatchedSegment> matchedSegmentsAsFirst = new ArrayList<>();

    @OneToMany(mappedBy = "secondSnippet", fetch = FetchType.LAZY)
    @Builder.Default
    private List<MatchedSegment> matchedSegmentsAsSecond = new ArrayList<>();

    @OneToMany(mappedBy = "firstSnippet", fetch = FetchType.LAZY)
    @Builder.Default
    private List<SimilarityResult> similarityResultsAsFirst = new ArrayList<>();

    @OneToMany(mappedBy = "secondSnippet", fetch = FetchType.LAZY)
    @Builder.Default
    private List<SimilarityResult> similarityResultsAsSecond = new ArrayList<>();

    @OneToMany(mappedBy = "firstSnippet", fetch = FetchType.LAZY)
    @Builder.Default
    private List<PlagiarismMatch> plagiarismMatchesAsFirst = new ArrayList<>();

    @OneToMany(mappedBy = "secondSnippet", fetch = FetchType.LAZY)
    @Builder.Default
    private List<PlagiarismMatch> plagiarismMatchesAsSecond = new ArrayList<>();

    @OneToMany(mappedBy = "snippet", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ClusterMember> clusterMembers = new ArrayList<>();
}
