package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class FingerprintIndex {

    private Integer fingerprintId;
    private String fingerprintHash;
    private String kgramHashes;
    private String snippetIds;
    private String positions;
    private Boolean isBaseFile;
    private BigDecimal fingerprintWeight;
    private LocalDateTime createdAt;

    public FingerprintIndex() {}

    public Integer getFingerprintId() { return fingerprintId; }
    public void setFingerprintId(Integer fingerprintId) { this.fingerprintId = fingerprintId; }

    public String getFingerprintHash() { return fingerprintHash; }
    public void setFingerprintHash(String fingerprintHash) { this.fingerprintHash = fingerprintHash; }

    public String getKgramHashes() { return kgramHashes; }
    public void setKgramHashes(String kgramHashes) { this.kgramHashes = kgramHashes; }

    public String getSnippetIds() { return snippetIds; }
    public void setSnippetIds(String snippetIds) { this.snippetIds = snippetIds; }

    public String getPositions() { return positions; }
    public void setPositions(String positions) { this.positions = positions; }

    public Boolean getIsBaseFile() { return isBaseFile; }
    public void setIsBaseFile(Boolean isBaseFile) { this.isBaseFile = isBaseFile; }

    public BigDecimal getFingerprintWeight() { return fingerprintWeight; }
    public void setFingerprintWeight(BigDecimal fingerprintWeight) { this.fingerprintWeight = fingerprintWeight; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}