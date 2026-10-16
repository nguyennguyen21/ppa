package makko.dev.domain.entity.view;

import makko.dev.domain.enums.ActorType;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

public class HumanVsAiByLanguageView {
    private String language;
    private ActorType actorType;
    private Long snippetCount;
    private BigDecimal avgComplexity;
    private BigDecimal avgNamingConsistency;
    private BigDecimal avgCommentRatio;
    private BigDecimal avgUniqueIdentifiers;

    public HumanVsAiByLanguageView() {}

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public ActorType getActorType() { return actorType; }
    public void setActorType(ActorType actorType) { this.actorType = actorType; }

    public Long getSnippetCount() { return snippetCount; }
    public void setSnippetCount(Long snippetCount) { this.snippetCount = snippetCount; }

    public BigDecimal getAvgComplexity() { return avgComplexity; }
    public void setAvgComplexity(BigDecimal avgComplexity) { this.avgComplexity = avgComplexity; }

    public BigDecimal getAvgNamingConsistency() { return avgNamingConsistency; }
    public void setAvgNamingConsistency(BigDecimal avgNamingConsistency) { this.avgNamingConsistency = avgNamingConsistency; }

    public BigDecimal getAvgCommentRatio() { return avgCommentRatio; }
    public void setAvgCommentRatio(BigDecimal avgCommentRatio) { this.avgCommentRatio = avgCommentRatio; }

    public BigDecimal getAvgUniqueIdentifiers() { return avgUniqueIdentifiers; }
    public void setAvgUniqueIdentifiers(BigDecimal avgUniqueIdentifiers) { this.avgUniqueIdentifiers = avgUniqueIdentifiers; }

    public static class HumanVsAiId implements Serializable {
        private String language;
        private String actorType;
        public HumanVsAiId() {}
        public HumanVsAiId(String language, String actorType) {
            this.language = language; this.actorType = actorType;
        }
        public String getLanguage() { return language; }
        public void setLanguage(String language) { this.language = language; }
        public String getActorType() { return actorType; }
        public void setActorType(String actorType) { this.actorType = actorType; }
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof HumanVsAiId)) return false;
            HumanVsAiId that = (HumanVsAiId) o;
            return Objects.equals(language, that.language) && Objects.equals(actorType, that.actorType);
        }
        @Override public int hashCode() { return Objects.hash(language, actorType); }
    }
}