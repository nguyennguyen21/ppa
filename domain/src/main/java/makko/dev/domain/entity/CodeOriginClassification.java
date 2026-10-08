package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CodeOriginClassification {

    private Integer classificationId;
    private CodeSnippet codeSnippet;
    private BigDecimal accuracy;
    private BigDecimal precisionMacro;
    private BigDecimal precisionMicro;
    private BigDecimal recall;
    private BigDecimal f1Score;
    private BigDecimal inferenceTimeMs;
    private String modelUsed;
    private String modelVersion;
    private String predictedOrigin;
    private BigDecimal confidenceScore;
    private LocalDateTime createdAt;

    public CodeOriginClassification() {}

    public Integer getClassificationId() { return classificationId; }
    public void setClassificationId(Integer classificationId) { this.classificationId = classificationId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public BigDecimal getAccuracy() { return accuracy; }
    public void setAccuracy(BigDecimal accuracy) { this.accuracy = accuracy; }

    public BigDecimal getPrecisionMacro() { return precisionMacro; }
    public void setPrecisionMacro(BigDecimal precisionMacro) { this.precisionMacro = precisionMacro; }

    public BigDecimal getPrecisionMicro() { return precisionMicro; }
    public void setPrecisionMicro(BigDecimal precisionMicro) { this.precisionMicro = precisionMicro; }

    public BigDecimal getRecall() { return recall; }
    public void setRecall(BigDecimal recall) { this.recall = recall; }

    public BigDecimal getF1Score() { return f1Score; }
    public void setF1Score(BigDecimal f1Score) { this.f1Score = f1Score; }

    public BigDecimal getInferenceTimeMs() { return inferenceTimeMs; }
    public void setInferenceTimeMs(BigDecimal inferenceTimeMs) { this.inferenceTimeMs = inferenceTimeMs; }

    public String getModelUsed() { return modelUsed; }
    public void setModelUsed(String modelUsed) { this.modelUsed = modelUsed; }

    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }

    public String getPredictedOrigin() { return predictedOrigin; }
    public void setPredictedOrigin(String predictedOrigin) { this.predictedOrigin = predictedOrigin; }

    public BigDecimal getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(BigDecimal confidenceScore) { this.confidenceScore = confidenceScore; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}