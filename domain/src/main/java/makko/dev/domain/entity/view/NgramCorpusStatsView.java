package makko.dev.domain.entity.view;

import java.io.Serializable;
import java.util.Objects;

public class NgramCorpusStatsView {
    private String ngramShort;
    private Integer ngramSize;
    private Long totalOccurrences;
    private Long documentFrequency;
    private Long totalDocuments;

    public NgramCorpusStatsView() {}

    public String getNgramShort() { return ngramShort; }
    public void setNgramShort(String ngramShort) { this.ngramShort = ngramShort; }

    public Integer getNgramSize() { return ngramSize; }
    public void setNgramSize(Integer ngramSize) { this.ngramSize = ngramSize; }

    public Long getTotalOccurrences() { return totalOccurrences; }
    public void setTotalOccurrences(Long totalOccurrences) { this.totalOccurrences = totalOccurrences; }

    public Long getDocumentFrequency() { return documentFrequency; }
    public void setDocumentFrequency(Long documentFrequency) { this.documentFrequency = documentFrequency; }

    public Long getTotalDocuments() { return totalDocuments; }
    public void setTotalDocuments(Long totalDocuments) { this.totalDocuments = totalDocuments; }

    public static class NgramCorpusStatsId implements Serializable {
        private String ngramShort;
        private Integer ngramSize;
        public NgramCorpusStatsId() {}
        public NgramCorpusStatsId(String ngramShort, Integer ngramSize) {
            this.ngramShort = ngramShort; this.ngramSize = ngramSize;
        }
        public String getNgramShort() { return ngramShort; }
        public void setNgramShort(String ngramShort) { this.ngramShort = ngramShort; }
        public Integer getNgramSize() { return ngramSize; }
        public void setNgramSize(Integer ngramSize) { this.ngramSize = ngramSize; }
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof NgramCorpusStatsId)) return false;
            NgramCorpusStatsId that = (NgramCorpusStatsId) o;
            return Objects.equals(ngramShort, that.ngramShort) && Objects.equals(ngramSize, that.ngramSize);
        }
        @Override public int hashCode() { return Objects.hash(ngramShort, ngramSize); }
    }
}