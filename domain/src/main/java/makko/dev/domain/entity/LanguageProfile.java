package makko.dev.domain.entity;

import makko.dev.domain.enums.CommentStyle;
import java.time.LocalDateTime;

public class LanguageProfile {
    private Integer profileId;
    private String languageCode; // e.g., 'c', 'java'
    private String languageName;
    private Boolean isActive;

    // Lexer Config
    private Boolean caseSensitive;
    private Boolean ignoreWhitespace;
    private CommentStyle commentStyle;

    // Parser Config
    private Boolean requiresSemicolon;
    private Boolean indentationMatters;

    // Normalization Rules (Stored as JSON String in DB, mapped to Object/String here)
    private String normalizationRules;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Getters and Setters
    public Integer getProfileId() { return profileId; }
    public void setProfileId(Integer profileId) { this.profileId = profileId; }

    public String getLanguageCode() { return languageCode; }
    public void setLanguageCode(String languageCode) { this.languageCode = languageCode; }

    public String getLanguageName() { return languageName; }
    public void setLanguageName(String languageName) { this.languageName = languageName; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    public Boolean getCaseSensitive() { return caseSensitive; }
    public void setCaseSensitive(Boolean caseSensitive) { this.caseSensitive = caseSensitive; }

    public Boolean getIgnoreWhitespace() { return ignoreWhitespace; }
    public void setIgnoreWhitespace(Boolean ignoreWhitespace) { this.ignoreWhitespace = ignoreWhitespace; }

    public CommentStyle getCommentStyle() { return commentStyle; }
    public void setCommentStyle(CommentStyle commentStyle) { this.commentStyle = commentStyle; }

    public Boolean getRequiresSemicolon() { return requiresSemicolon; }
    public void setRequiresSemicolon(Boolean requiresSemicolon) { this.requiresSemicolon = requiresSemicolon; }

    public Boolean getIndentationMatters() { return indentationMatters; }
    public void setIndentationMatters(Boolean indentationMatters) { this.indentationMatters = indentationMatters; }

    public String getNormalizationRules() { return normalizationRules; }
    public void setNormalizationRules(String normalizationRules) { this.normalizationRules = normalizationRules; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}