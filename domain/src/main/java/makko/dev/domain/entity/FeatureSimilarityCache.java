package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class FeatureSimilarityCache {

    private CodeSnippet firstSnippet;
    private CodeSnippet secondSnippet;
    private BigDecimal codeMetricsSim;
    private BigDecimal codeStructureSim;
    private BigDecimal namingConsistencySim;
    private BigDecimal readabilitySim;
    private BigDecimal formattingSim;
    private BigDecimal complexitySim;
    private BigDecimal identifierSim;
    private BigDecimal overallFeatureSim;
    private LocalDateTime lastUpdated;

    public FeatureSimilarityCache() {}

    public CodeSnippet getFirstSnippet() { return firstSnippet; }
    public void setFirstSnippet(CodeSnippet firstSnippet) { this.firstSnippet = firstSnippet; }

    public CodeSnippet getSecondSnippet() { return secondSnippet; }
    public void setSecondSnippet(CodeSnippet secondSnippet) { this.secondSnippet = secondSnippet; }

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

    public LocalDateTime getLastUpdated() { return lastUpdated; }
    public void setLastUpdated(LocalDateTime lastUpdated) { this.lastUpdated = lastUpdated; }
}