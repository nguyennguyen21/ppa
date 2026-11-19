package makko.dev.application.dto.result;

import java.util.List;

/**
 * Ket qua nhan dien AI tra ve cho API (M5.1).
 */
public class MlClassificationResult {

    private String modelVersion;
    private String featureVersion;
    private String datasetVersion;
    private double probHuman;
    private double probAi;
    private double aiThreshold;
    private String status; // ai / human / trung gian / unknown / khong du du lieu
    private List<String> contributingFeatures;
    private long processingTimeMs;

    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }

    public String getFeatureVersion() { return featureVersion; }
    public void setFeatureVersion(String featureVersion) { this.featureVersion = featureVersion; }

    public String getDatasetVersion() { return datasetVersion; }
    public void setDatasetVersion(String datasetVersion) { this.datasetVersion = datasetVersion; }

    public double getProbHuman() { return probHuman; }
    public void setProbHuman(double probHuman) { this.probHuman = probHuman; }

    public double getProbAi() { return probAi; }
    public void setProbAi(double probAi) { this.probAi = probAi; }

    public double getAiThreshold() { return aiThreshold; }
    public void setAiThreshold(double aiThreshold) { this.aiThreshold = aiThreshold; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public List<String> getContributingFeatures() { return contributingFeatures; }
    public void setContributingFeatures(List<String> contributingFeatures) { this.contributingFeatures = contributingFeatures; }

    public long getProcessingTimeMs() { return processingTimeMs; }
    public void setProcessingTimeMs(long processingTimeMs) { this.processingTimeMs = processingTimeMs; }
}
