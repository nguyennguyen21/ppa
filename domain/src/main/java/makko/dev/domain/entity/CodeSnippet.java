package makko.dev.domain.entity;

import makko.dev.domain.enums.DetectionMethod;
import makko.dev.domain.enums.SnippetStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class CodeSnippet {

    private Integer codeId;
    private String language;
    private String languageVersion;
    private String detectedLanguage;
    private BigDecimal languageConfidence;
    private DetectionMethod detectionMethod;
    private String languageFamily;
    private String studentName;
    private String luruB0C2L6u;
    private String algorithmName;
    private String digest;
    private LocalDateTime insertedAt;
    private Actor actor;
    private String filePath;
    private String fileName;
    private Long fileSizeBytes;
    private String rawContent;
    private String normalizedContent;
    private String submissionBatch;
    private String assignmentId;
    private SnippetStatus status;
    private String processingNotes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Relationships
    private List<CodeSnippetToken> tokens = new ArrayList<>();
    private List<PreprocessingLog> preprocessingLogs = new ArrayList<>();
    private List<AstAnalysis> astAnalyses = new ArrayList<>();
    private List<CodeAdvancedMetrics> advancedMetrics = new ArrayList<>();
    private CodeFeatureMetrics featureMetrics;
    private List<CodeOriginClassification> originClassifications = new ArrayList<>();
    private List<KgramIndex> kgramIndices = new ArrayList<>();
    private List<TfidfVector> tfidfVectors = new ArrayList<>();
    private List<NgramData> ngramDataList = new ArrayList<>();
    private List<ProcessingQueue> processingQueues = new ArrayList<>();
    private List<FeatureVector> featureVectors = new ArrayList<>();
    private SnippetOverviewCache overviewCache;
    private List<MatchedSegment> matchedSegmentsAsFirst = new ArrayList<>();
    private List<MatchedSegment> matchedSegmentsAsSecond = new ArrayList<>();
    private List<SimilarityResult> similarityResultsAsFirst = new ArrayList<>();
    private List<SimilarityResult> similarityResultsAsSecond = new ArrayList<>();
    private List<PlagiarismMatch> plagiarismMatchesAsFirst = new ArrayList<>();
    private List<PlagiarismMatch> plagiarismMatchesAsSecond = new ArrayList<>();
    private List<ClusterMember> clusterMembers = new ArrayList<>();

    public CodeSnippet() {}

    // Getters & Setters
    public Integer getCodeId() { return codeId; }
    public void setCodeId(Integer codeId) { this.codeId = codeId; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getLanguageVersion() { return languageVersion; }
    public void setLanguageVersion(String languageVersion) { this.languageVersion = languageVersion; }

    public String getDetectedLanguage() { return detectedLanguage; }
    public void setDetectedLanguage(String detectedLanguage) { this.detectedLanguage = detectedLanguage; }

    public BigDecimal getLanguageConfidence() { return languageConfidence; }
    public void setLanguageConfidence(BigDecimal languageConfidence) { this.languageConfidence = languageConfidence; }

    public DetectionMethod getDetectionMethod() { return detectionMethod; }
    public void setDetectionMethod(DetectionMethod detectionMethod) { this.detectionMethod = detectionMethod; }

    public String getLanguageFamily() { return languageFamily; }
    public void setLanguageFamily(String languageFamily) { this.languageFamily = languageFamily; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getLuruB0C2L6u() { return luruB0C2L6u; }
    public void setLuruB0C2L6u(String luruB0C2L6u) { this.luruB0C2L6u = luruB0C2L6u; }

    public String getAlgorithmName() { return algorithmName; }
    public void setAlgorithmName(String algorithmName) { this.algorithmName = algorithmName; }

    public String getDigest() { return digest; }
    public void setDigest(String digest) { this.digest = digest; }

    public LocalDateTime getInsertedAt() { return insertedAt; }
    public void setInsertedAt(LocalDateTime insertedAt) { this.insertedAt = insertedAt; }

    public Actor getActor() { return actor; }
    public void setActor(Actor actor) { this.actor = actor; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public Long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }

    public String getRawContent() { return rawContent; }
    public void setRawContent(String rawContent) { this.rawContent = rawContent; }

    public String getNormalizedContent() { return normalizedContent; }
    public void setNormalizedContent(String normalizedContent) { this.normalizedContent = normalizedContent; }

    public String getSubmissionBatch() { return submissionBatch; }
    public void setSubmissionBatch(String submissionBatch) { this.submissionBatch = submissionBatch; }

    public String getAssignmentId() { return assignmentId; }
    public void setAssignmentId(String assignmentId) { this.assignmentId = assignmentId; }

    public SnippetStatus getStatus() { return status; }
    public void setStatus(SnippetStatus status) { this.status = status; }

    public String getProcessingNotes() { return processingNotes; }
    public void setProcessingNotes(String processingNotes) { this.processingNotes = processingNotes; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<CodeSnippetToken> getTokens() { return tokens; }
    public void setTokens(List<CodeSnippetToken> tokens) { this.tokens = tokens; }

    public List<PreprocessingLog> getPreprocessingLogs() { return preprocessingLogs; }
    public void setPreprocessingLogs(List<PreprocessingLog> preprocessingLogs) { this.preprocessingLogs = preprocessingLogs; }

    public List<AstAnalysis> getAstAnalyses() { return astAnalyses; }
    public void setAstAnalyses(List<AstAnalysis> astAnalyses) { this.astAnalyses = astAnalyses; }

    public List<CodeAdvancedMetrics> getAdvancedMetrics() { return advancedMetrics; }
    public void setAdvancedMetrics(List<CodeAdvancedMetrics> advancedMetrics) { this.advancedMetrics = advancedMetrics; }

    public CodeFeatureMetrics getFeatureMetrics() { return featureMetrics; }
    public void setFeatureMetrics(CodeFeatureMetrics featureMetrics) { this.featureMetrics = featureMetrics; }

    public List<CodeOriginClassification> getOriginClassifications() { return originClassifications; }
    public void setOriginClassifications(List<CodeOriginClassification> originClassifications) { this.originClassifications = originClassifications; }

    public List<KgramIndex> getKgramIndices() { return kgramIndices; }
    public void setKgramIndices(List<KgramIndex> kgramIndices) { this.kgramIndices = kgramIndices; }

    public List<TfidfVector> getTfidfVectors() { return tfidfVectors; }
    public void setTfidfVectors(List<TfidfVector> tfidfVectors) { this.tfidfVectors = tfidfVectors; }

    public List<NgramData> getNgramDataList() { return ngramDataList; }
    public void setNgramDataList(List<NgramData> ngramDataList) { this.ngramDataList = ngramDataList; }

    public List<ProcessingQueue> getProcessingQueues() { return processingQueues; }
    public void setProcessingQueues(List<ProcessingQueue> processingQueues) { this.processingQueues = processingQueues; }

    public List<FeatureVector> getFeatureVectors() { return featureVectors; }
    public void setFeatureVectors(List<FeatureVector> featureVectors) { this.featureVectors = featureVectors; }

    public SnippetOverviewCache getOverviewCache() { return overviewCache; }
    public void setOverviewCache(SnippetOverviewCache overviewCache) { this.overviewCache = overviewCache; }

    public List<MatchedSegment> getMatchedSegmentsAsFirst() { return matchedSegmentsAsFirst; }
    public void setMatchedSegmentsAsFirst(List<MatchedSegment> matchedSegmentsAsFirst) { this.matchedSegmentsAsFirst = matchedSegmentsAsFirst; }

    public List<MatchedSegment> getMatchedSegmentsAsSecond() { return matchedSegmentsAsSecond; }
    public void setMatchedSegmentsAsSecond(List<MatchedSegment> matchedSegmentsAsSecond) { this.matchedSegmentsAsSecond = matchedSegmentsAsSecond; }

    public List<SimilarityResult> getSimilarityResultsAsFirst() { return similarityResultsAsFirst; }
    public void setSimilarityResultsAsFirst(List<SimilarityResult> similarityResultsAsFirst) { this.similarityResultsAsFirst = similarityResultsAsFirst; }

    public List<SimilarityResult> getSimilarityResultsAsSecond() { return similarityResultsAsSecond; }
    public void setSimilarityResultsAsSecond(List<SimilarityResult> similarityResultsAsSecond) { this.similarityResultsAsSecond = similarityResultsAsSecond; }

    public List<PlagiarismMatch> getPlagiarismMatchesAsFirst() { return plagiarismMatchesAsFirst; }
    public void setPlagiarismMatchesAsFirst(List<PlagiarismMatch> plagiarismMatchesAsFirst) { this.plagiarismMatchesAsFirst = plagiarismMatchesAsFirst; }

    public List<PlagiarismMatch> getPlagiarismMatchesAsSecond() { return plagiarismMatchesAsSecond; }
    public void setPlagiarismMatchesAsSecond(List<PlagiarismMatch> plagiarismMatchesAsSecond) { this.plagiarismMatchesAsSecond = plagiarismMatchesAsSecond; }

    public List<ClusterMember> getClusterMembers() { return clusterMembers; }
    public void setClusterMembers(List<ClusterMember> clusterMembers) { this.clusterMembers = clusterMembers; }
}