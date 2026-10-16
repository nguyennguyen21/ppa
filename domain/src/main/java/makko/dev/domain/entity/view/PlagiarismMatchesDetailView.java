package makko.dev.domain.entity.view;

import makko.dev.domain.enums.MethodType;
import makko.dev.domain.enums.Severity;
import java.math.BigDecimal;

public class PlagiarismMatchesDetailView {
    private Integer plagiarismMatchesId;
    private String studentFirst;
    private String langFirst;
    private String studentSecond;
    private String langSecond;
    private BigDecimal similarityPercentage;
    private Severity severityLevel;
    private Boolean isReviewed;
    private MethodType methodType;
    private BigDecimal methodScore;

    public PlagiarismMatchesDetailView() {}

    public Integer getPlagiarismMatchesId() { return plagiarismMatchesId; }
    public void setPlagiarismMatchesId(Integer plagiarismMatchesId) { this.plagiarismMatchesId = plagiarismMatchesId; }

    public String getStudentFirst() { return studentFirst; }
    public void setStudentFirst(String studentFirst) { this.studentFirst = studentFirst; }

    public String getLangFirst() { return langFirst; }
    public void setLangFirst(String langFirst) { this.langFirst = langFirst; }

    public String getStudentSecond() { return studentSecond; }
    public void setStudentSecond(String studentSecond) { this.studentSecond = studentSecond; }

    public String getLangSecond() { return langSecond; }
    public void setLangSecond(String langSecond) { this.langSecond = langSecond; }

    public BigDecimal getSimilarityPercentage() { return similarityPercentage; }
    public void setSimilarityPercentage(BigDecimal similarityPercentage) { this.similarityPercentage = similarityPercentage; }

    public Severity getSeverityLevel() { return severityLevel; }
    public void setSeverityLevel(Severity severityLevel) { this.severityLevel = severityLevel; }

    public Boolean getIsReviewed() { return isReviewed; }
    public void setIsReviewed(Boolean isReviewed) { this.isReviewed = isReviewed; }

    public MethodType getMethodType() { return methodType; }
    public void setMethodType(MethodType methodType) { this.methodType = methodType; }

    public BigDecimal getMethodScore() { return methodScore; }
    public void setMethodScore(BigDecimal methodScore) { this.methodScore = methodScore; }
}