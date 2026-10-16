package makko.dev.domain.entity.view;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

public class FeatureSimilaritySummaryView {
    private Integer snippetFirstId;
    private Integer snippetSecondId;
    private BigDecimal codeMetricsSim;
    private BigDecimal codeStructureSim;
    private BigDecimal namingConsistencySim;
    private BigDecimal readabilitySim;
    private BigDecimal formattingSim;
    private BigDecimal complexitySim;
    private BigDecimal identifierSim;
    private BigDecimal overallFeatureSim;

    public FeatureSimilaritySummaryView() {}

    public Integer getSnippetFirstId() { return snippetFirstId; }
    public void setSnippetFirstId(Integer snippetFirstId) { this.snippetFirstId = snippetFirstId; }

    public Integer getSnippetSecondId() { return snippetSecondId; }
    public void setSnippetSecondId(Integer snippetSecondId) { this.snippetSecondId = snippetSecondId; }

    public BigDecimal getCodeMetricsSim() { return codeMetricsSim; }
    public void setCodeMetricsSim(BigDecimal codeMetricsSim) { this.codeMetricsSim = codeMetricsSim; }

    public BigDecimal getCodeStructureSim() { return codeStructureSim; }
    public void setCodeStructureSim(BigDecimal codeStructureSim) { this.codeStructureSim = codeStructureSim; }

    public BigDecimal getNamingConsistencySim() { return namingConsistencySim; }
    public void setNamingConsistencySim(BigDecimal namingConsistencySim) { this.namingConsistencySim = namingConsistencySim; }

    public BigDecimal getReadabilitySim() { return readabilitySim; }
    public void setReadabilitySim(BigDecimal readabilitySim) { this.readabilitySim = readabilitySim; }

    public BigDecimal getFormattingSim() { return formattingSim; }
    public void setFormattingSim(BigDecimal formattingSim) { this.formattingSim = formattingSim; }

    public BigDecimal getComplexitySim() { return complexitySim; }
    public void setComplexitySim(BigDecimal complexitySim) { this.complexitySim = complexitySim; }

    public BigDecimal getIdentifierSim() { return identifierSim; }
    public void setIdentifierSim(BigDecimal identifierSim) { this.identifierSim = identifierSim; }

    public BigDecimal getOverallFeatureSim() { return overallFeatureSim; }
    public void setOverallFeatureSim(BigDecimal overallFeatureSim) { this.overallFeatureSim = overallFeatureSim; }

    public static class FeatureSimSummaryId implements Serializable {
        private Integer snippetFirstId;
        private Integer snippetSecondId;
        public FeatureSimSummaryId() {}
        public FeatureSimSummaryId(Integer first, Integer second) {
            this.snippetFirstId = first; this.snippetSecondId = second;
        }
        public Integer getSnippetFirstId() { return snippetFirstId; }
        public void setSnippetFirstId(Integer snippetFirstId) { this.snippetFirstId = snippetFirstId; }
        public Integer getSnippetSecondId() { return snippetSecondId; }
        public void setSnippetSecondId(Integer snippetSecondId) { this.snippetSecondId = snippetSecondId; }
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof FeatureSimSummaryId)) return false;
            FeatureSimSummaryId that = (FeatureSimSummaryId) o;
            return Objects.equals(snippetFirstId, that.snippetFirstId) && Objects.equals(snippetSecondId, that.snippetSecondId);
        }
        @Override public int hashCode() { return Objects.hash(snippetFirstId, snippetSecondId); }
    }
}