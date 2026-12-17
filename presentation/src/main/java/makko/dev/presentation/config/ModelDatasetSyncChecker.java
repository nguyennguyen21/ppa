package makko.dev.presentation.config;

import makko.dev.application.service.ml.model.ModelPathResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Kiem tra dong bo giua dataset_meta.json va model_metadata.json khi ung dung khoi dong.
 * Kiem tra hash, trainSize, testSize, groupCount, leakageCheckStatus.
 * Chi canh bao, khong chan ung dung.
 */
@Component
public class ModelDatasetSyncChecker {

    private static final Logger log = LoggerFactory.getLogger(ModelDatasetSyncChecker.class);
    private static final Pattern HASH = Pattern.compile("\"datasetHash\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern TRAIN_SIZE = Pattern.compile("\"trainSize\"\\s*:\\s*(\\d+)");
    private static final Pattern TEST_SIZE = Pattern.compile("\"testSize\"\\s*:\\s*(\\d+)");
    private static final Pattern GROUP_COUNT = Pattern.compile("\"groupCount\"\\s*:\\s*(\\d+)");
    private static final Pattern LEAKAGE = Pattern.compile("\"leakageCheckStatus\"\\s*:\\s*\"([^\"]*)\"");

    @EventListener(ApplicationReadyEvent.class)
    public void check() {
        try {
            File datasetMeta = resolve("Data/dataset_meta.json", "presentation/Data/dataset_meta.json");
            // Pipeline ghi metadata cung thu muc voi model bundle (project root/ml).
            File modelMeta = ModelPathResolver.resolve("ml/model_metadata.json", "ml/model_metadata.json");
            if (!datasetMeta.exists() || !modelMeta.exists()) {
                log.warn("ModelDatasetSyncChecker: thieu file metadata (dataset={}, model={})",
                        datasetMeta.exists(), modelMeta.exists());
                return;
            }
            String d = Files.readString(datasetMeta.toPath());
            String m = Files.readString(modelMeta.toPath());

            // dataset hash: in model metadata it is nested under "dataset"
            String dh = find(HASH, d);
            String mh = findNestedHash(m);
            if (dh == null || mh == null || !dh.equals(mh)) {
                log.warn("ModelDatasetSyncChecker: dataset hash khong dong bo: dataset={} model={}", dh, mh);
            } else {
                log.info("ModelDatasetSyncChecker: dataset hash dong bo (hash={})", dh);
            }

            checkField("trainSize", TRAIN_SIZE, d, datasetSection(m));
            checkField("testSize", TEST_SIZE, d, datasetSection(m));
            checkField("groupCount", GROUP_COUNT, d, datasetSection(m));

            String leakage = find(LEAKAGE, d);
            if (leakage != null && !leakage.toLowerCase().startsWith("passed")) {
                log.warn("ModelDatasetSyncChecker: leakage check status = {}", leakage);
            }
        } catch (Exception e) {
            log.warn("ModelDatasetSyncChecker failed: {}", e.getMessage());
        }
    }

    private static File resolve(String... candidates) {
        for (String c : candidates) {
            File f = new File(c);
            if (f.exists()) return f;
        }
        return new File(candidates[0]);
    }

    private static String find(Pattern p, String text) {
        Matcher m = p.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private static String findNestedHash(String modelText) {
        // model metadata stores dataset hash under "dataset": { "datasetHash": "..." }
        Pattern p = Pattern.compile("\"datasetHash\"\\s*:\\s*\"([^\"]+)\"");
        Matcher m = p.matcher(modelText);
        return m.find() ? m.group(1) : null;
    }

    /**
     * Tra ve khoi {@code "dataset": { ... }} trong model metadata.
     *
     * <p>Model co the duoc huan luyen tren corpus lon hon (K3) va chi luu
     * dataset PPA o khoi con. So sanh thang trainSize/testSize voi cap tren cung
     * se bao lech gia. Neu khong co khoi con thi giu nguyen hanh vi cu.</p>
     */
    static String datasetSection(String modelText) {
        Matcher m = Pattern.compile("\"dataset\"\\s*:\\s*\\{").matcher(modelText);
        if (!m.find()) {
            return modelText;
        }
        int start = m.end() - 1;
        int depth = 0;
        for (int i = start; i < modelText.length(); i++) {
            char c = modelText.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return modelText.substring(start, i + 1);
                }
            }
        }
        return modelText;
    }

    private static void checkField(String name, Pattern p, String d, String m) {
        String dv = find(p, d);
        String mv = find(p, m);
        if (dv != null && mv != null && !dv.equals(mv)) {
            log.warn("ModelDatasetSyncChecker: {} khong dong bo: dataset={} model={}", name, dv, mv);
        }
    }
}
