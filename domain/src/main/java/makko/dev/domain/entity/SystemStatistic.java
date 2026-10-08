package makko.dev.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class SystemStatistic {

    private Integer statId;
    private LocalDate statDate;
    private String statKey;
    private Long statValue;
    private String statDetail;
    private LocalDateTime createdAt;

    public SystemStatistic() {}

    public Integer getStatId() { return statId; }
    public void setStatId(Integer statId) { this.statId = statId; }

    public LocalDate getStatDate() { return statDate; }
    public void setStatDate(LocalDate statDate) { this.statDate = statDate; }

    public String getStatKey() { return statKey; }
    public void setStatKey(String statKey) { this.statKey = statKey; }

    public Long getStatValue() { return statValue; }
    public void setStatValue(Long statValue) { this.statValue = statValue; }

    public String getStatDetail() { return statDetail; }
    public void setStatDetail(String statDetail) { this.statDetail = statDetail; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}