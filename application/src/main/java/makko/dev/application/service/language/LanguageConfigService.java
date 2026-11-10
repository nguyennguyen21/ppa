package makko.dev.application.service.language;

import makko.dev.domain.entity.LanguageProfile;
import makko.dev.domain.repository.LanguageProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class LanguageConfigService {

    private static final Logger log = LoggerFactory.getLogger(LanguageConfigService.class);
    private final LanguageProfileRepository profileRepo;

    public LanguageConfigService(LanguageProfileRepository profileRepo) {
        this.profileRepo = profileRepo;
    }

    /**
     * Lấy cấu hình cho ngôn ngữ được phát hiện.
     * Nếu không tìm thấy, trả về cấu hình mặc định (Fallback to C-like).
     */
    public LanguageProfile getConfigForLanguage(String languageCode) {
        if (languageCode == null) languageCode = "unknown";

        Optional<LanguageProfile> profileOpt = profileRepo.findByLanguageCode(languageCode.toLowerCase());

        if (profileOpt.isPresent()) {
            return profileOpt.get();
        } else {
            log.warn("No profile found for language '{}'. Using default C-like configuration.", languageCode);
            // Trả về một profile mặc định hoặc ném exception tùy nghiệp vụ
            // Ở đây ta tạo tạm một object default
            LanguageProfile defaultProfile = new LanguageProfile();
            defaultProfile.setLanguageCode(languageCode);
            defaultProfile.setCaseSensitive(true);
            defaultProfile.setRequiresSemicolon(true);
            defaultProfile.setIndentationMatters(false);
            return defaultProfile;
        }
    }
}