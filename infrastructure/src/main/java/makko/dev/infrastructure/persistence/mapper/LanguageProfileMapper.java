package makko.dev.infrastructure.persistence.mapper;

import makko.dev.domain.entity.LanguageProfile;
import makko.dev.infrastructure.persistence.model.LanguageProfiles;
import org.springframework.stereotype.Component;

@Component
public class LanguageProfileMapper {

    public LanguageProfiles toEntity(LanguageProfile domain) {
        if (domain == null) return null;
        return LanguageProfiles.builder()
                .profileId(domain.getProfileId())
                .languageCode(domain.getLanguageCode())
                .caseSensitive(domain.getCaseSensitive())
                .ignoreWhitespace(domain.getIgnoreWhitespace())
                .commentStyle(domain.getCommentStyle())
                .requiresSemicolon(domain.getRequiresSemicolon())
                .indentationMatters(domain.getIndentationMatters())
                .normalizationRules(domain.getNormalizationRules())
                .createdAt(domain.getCreatedAt())
                .updatedAt(domain.getUpdatedAt())
                .build();
    }

    public LanguageProfile toDomain(LanguageProfiles entity) {
        if (entity == null) return null;
        LanguageProfile domain = new LanguageProfile();
        domain.setProfileId(entity.getProfileId());
        domain.setLanguageCode(entity.getLanguageCode());
        // language_name / is_active come from the normalized `language` table
        if (entity.getLanguage() != null) {
            domain.setLanguageName(entity.getLanguage().getLanguageName());
            domain.setIsActive(entity.getLanguage().getIsActive());
        }
        domain.setCaseSensitive(entity.getCaseSensitive());
        domain.setIgnoreWhitespace(entity.getIgnoreWhitespace());
        domain.setCommentStyle(entity.getCommentStyle());
        domain.setRequiresSemicolon(entity.getRequiresSemicolon());
        domain.setIndentationMatters(entity.getIndentationMatters());
        domain.setNormalizationRules(entity.getNormalizationRules());
        domain.setCreatedAt(entity.getCreatedAt());
        domain.setUpdatedAt(entity.getUpdatedAt());
        return domain;
    }
}
