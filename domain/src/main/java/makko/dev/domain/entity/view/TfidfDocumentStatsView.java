package makko.dev.domain.entity.view;

import java.math.BigDecimal;

public class TfidfDocumentStatsView {
    private String termShort;
    private Long documentFrequency;
    private Long totalDocuments;
    private BigDecimal idfValue;

    public TfidfDocumentStatsView() {}

    public String getTermShort() { return termShort; }
    public void setTermShort(String termShort) { this.termShort = termShort; }

    public Long getDocumentFrequency() { return documentFrequency; }
    public void setDocumentFrequency(Long documentFrequency) { this.documentFrequency = documentFrequency; }

    public Long getTotalDocuments() { return totalDocuments; }
    public void setTotalDocuments(Long totalDocuments) { this.totalDocuments = totalDocuments; }

    public BigDecimal getIdfValue() { return idfValue; }
    public void setIdfValue(BigDecimal idfValue) { this.idfValue = idfValue; }
}