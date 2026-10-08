package makko.dev.domain.entity;

import java.time.LocalDateTime;

public class SegmentFingerprint {

    private Integer matchedSegmentId;
    private String fingerprint;
    private Integer fingerprintPosition;
    private String segmentHash;
    private Integer segmentLength;
    private Boolean isVerified;
    private LocalDateTime createdAt;

    public SegmentFingerprint() {}

    public Integer getMatchedSegmentId() { return matchedSegmentId; }
    public void setMatchedSegmentId(Integer matchedSegmentId) { this.matchedSegmentId = matchedSegmentId; }

    public String getFingerprint() { return fingerprint; }
    public void setFingerprint(String fingerprint) { this.fingerprint = fingerprint; }

    public Integer getFingerprintPosition() { return fingerprintPosition; }
    public void setFingerprintPosition(Integer fingerprintPosition) { this.fingerprintPosition = fingerprintPosition; }

    public String getSegmentHash() { return segmentHash; }
    public void setSegmentHash(String segmentHash) { this.segmentHash = segmentHash; }

    public Integer getSegmentLength() { return segmentLength; }
    public void setSegmentLength(Integer segmentLength) { this.segmentLength = segmentLength; }

    public Boolean getIsVerified() { return isVerified; }
    public void setIsVerified(Boolean isVerified) { this.isVerified = isVerified; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}