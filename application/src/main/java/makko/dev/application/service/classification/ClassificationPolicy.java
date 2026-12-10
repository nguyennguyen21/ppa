package makko.dev.application.service.classification;

import jakarta.annotation.PostConstruct;
import makko.dev.application.service.ml.evaluation.ClassificationDecision;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Mot nguon cau hinh duy nhat cho cac nguong phan loai human / AI.
 *
 * <p>Truoc day moi noi tu dat mot nguong khac nhau (0.50, 0.40, 0.65/0.35...)
 * nen cung mot snippet co the duoc ket luan khac nhau tuy API. Lop nay gom
 * cac nguong ve mot cho, doc tu cau hinh {@code ppa.classification.*} va duoc
 * dung boi {@link AiLineDetectionService} va
 * {@link makko.dev.application.service.ml.model.WekaClassificationService}.</p>
 *
 * <p>Quy tac: {@code P(AI) >= aiThreshold} la AI; {@code P(AI) < uncertainLow}
 * la Human; khoang con lai la "trung gian". {@code aiThreshold} la nguon su
 * that duy nhat cho nguong AI.</p>
 */
@Component
public class ClassificationPolicy {

    private static final Logger log = LoggerFactory.getLogger(ClassificationPolicy.class);

    public static final double DEFAULT_AI_THRESHOLD = 0.50;
    public static final double DEFAULT_UNCERTAIN_LOW = 0.40;

    /** Nguong P(AI) de ket luan la AI. */
    @Value("${ppa.classification.ai-threshold:0.50}")
    private double aiThreshold = DEFAULT_AI_THRESHOLD;

    /** Duoi nguong nay la Human. */
    @Value("${ppa.classification.uncertain-low:0.40}")
    private double uncertainLow = DEFAULT_UNCERTAIN_LOW;

    /**
     * Giu lai de tuong thich cau hinh cu. Binh thuong phai bang
     * {@link #aiThreshold}; neu lech thi {@code aiThreshold} thang.
     */
    @Value("${ppa.classification.uncertain-high:0.50}")
    private double uncertainHigh = DEFAULT_AI_THRESHOLD;

    @PostConstruct
    void normalize() {
        double requestedHigh = clamp01(uncertainHigh);
        double safeThreshold = clamp01(aiThreshold);
        if (Math.abs(requestedHigh - safeThreshold) > 1e-9) {
            log.warn("ppa.classification.uncertain-high={} khac ai-threshold={}; dung ai-threshold.",
                    requestedHigh, safeThreshold);
        }
        this.aiThreshold = safeThreshold;
        this.uncertainHigh = safeThreshold;

        double safeLow = clamp01(uncertainLow);
        if (safeLow > this.aiThreshold) {
            log.warn("ppa.classification.uncertain-low={} vuot ai-threshold={}; gioi han ve ai-threshold.",
                    safeLow, this.aiThreshold);
            safeLow = this.aiThreshold;
        }
        this.uncertainLow = safeLow;

        log.info("ClassificationPolicy loaded: aiThreshold={}, uncertainLow={}",
                this.aiThreshold, this.uncertainLow);
    }

    public double getAiThreshold() {
        return aiThreshold;
    }

    public double getUncertainLow() {
        return uncertainLow;
    }

    public double getUncertainHigh() {
        return uncertainHigh;
    }

    /** Phan loai mot xac suat AI bang dung mot quy tac duy nhat. */
    public String classify(double probAi) {
        return ClassificationDecision.decide(probAi, uncertainLow, aiThreshold);
    }

    public String describe() {
        return String.format("aiThreshold=%.2f, uncertainLow=%.2f, uncertainHigh=%.2f",
                aiThreshold, uncertainLow, uncertainHigh);
    }

    private static double clamp01(double value) {
        if (Double.isNaN(value)) return 0.0;
        return Math.max(0.0, Math.min(1.0, value));
    }
}
