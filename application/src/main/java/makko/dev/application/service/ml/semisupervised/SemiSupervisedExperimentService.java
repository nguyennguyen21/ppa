package makko.dev.application.service.ml.semisupervised;

import makko.dev.application.service.ml.model.WekaClassificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chay thuc nghiem semi-supervised theo cac kich ban de xuat:
 *   - 100% du lieu co nhan (baseline).
 *   - 50% du lieu co nhan + du lieu khong nhan (pseudo-label).
 *   - 25% du lieu co nhan + du lieu khong nhan (pseudo-label).
 *
 * Nguyen tac:
 *   - Random Forest hien tai (baseline) van duoc giu.
 *   - Khong ghi de nhan that.
 *   - Du lieu chua nhan khong bao gio vao tap kiem thu.
 *   - Chi danh gia tren tap test co nhan that.
 */
@Service
public class SemiSupervisedExperimentService {

    private static final Logger log = LoggerFactory.getLogger(SemiSupervisedExperimentService.class);

    private final SemiSupervisedTrainer trainer = new SemiSupervisedTrainer();
    private final PseudoLabelingService pseudoLabeling = new PseudoLabelingService();

    /**
     * @param labeledTrain  tap train co nhan that (features + label).
     * @param unlabeledExtra du lieu chua nhan (chi features), co the rong/null.
     * @param test          tap kiem thu co nhan that (chi danh gia).
     * @param featureNames  danh sach ten feature (model-space).
     * @param fractions     cac ty le du lieu co nhan (vd 1.0, 0.5, 0.25).
     * @param config        cau hinh.
     */
    public List<ScenarioResult> run(
            List<WekaClassificationService.TrainingSample> labeledTrain,
            List<double[]> unlabeledExtra,
            List<WekaClassificationService.TrainingSample> test,
            String[] featureNames,
            List<Double> fractions,
            SemiSupervisedConfig config) throws Exception {

        if (labeledTrain == null || labeledTrain.isEmpty()) {
            throw new IllegalArgumentException("labeledTrain rong");
        }
        if (test == null || test.isEmpty()) {
            throw new IllegalArgumentException("test set rong");
        }
        if (featureNames == null || featureNames.length == 0) {
            throw new IllegalArgumentException("featureNames rong");
        }
        if (fractions == null || fractions.isEmpty()) {
            fractions = List.of(1.0, 0.5, 0.25);
        }
        if (config == null) config = SemiSupervisedConfig.defaults();

        List<ScenarioResult> results = new ArrayList<>();
        for (double frac : fractions) {
            frac = Math.max(0.05, Math.min(1.0, frac));
            // Stratified split: giu ty le lop.
            Split split = stratifiedSplit(labeledTrain, frac);
            List<WekaClassificationService.TrainingSample> labeled = split.labeled;
            // phan con lai cua train tro thanh "chua nhan" (bo nhan)
            List<double[]> unlabeled = new ArrayList<>();
            for (WekaClassificationService.TrainingSample s : split.unlabeled) {
                unlabeled.add(s.features.clone());
            }
            if (unlabeledExtra != null) {
                for (double[] x : unlabeledExtra) {
                    if (x != null) unlabeled.add(x.clone());
                }
            }

            // Pipeline 1: baseline chi hoc du lieu co nhan.
            RfModel baseline = trainer.trainBaseline(labeled, config.baselineTrees(), config.seed(), featureNames);

            // Pseudo-labeling tren du lieu chua nhan.
            PseudoLabelingService.PseudoResult pr = pseudoLabeling.pseudoLabel(
                    baseline::probAi, unlabeled, config.confidenceThreshold());

            // Pipeline 2: semi-supervised.
            RfModel semi = trainer.trainSemi(
                    labeled, pr.accepted, config.pseudoWeight(),
                    config.trees(), config.seed(), featureNames);

            EvaluationMetrics baseMetrics = baseline.evaluate(test);
            EvaluationMetrics semiMetrics = semi.evaluate(test);

            results.add(new ScenarioResult(
                    frac, labeled.size(), unlabeled.size(),
                    pr.accepted.size(), pr.rejected,
                    baseMetrics, semiMetrics));

            log.info("Scenario frac={} labeled={} unlabeled={} pseudoAccepted={} baseF1={} semiF1={}",
                    frac, labeled.size(), unlabeled.size(), pr.accepted.size(),
                    baseMetrics.f1Macro(), semiMetrics.f1Macro());
        }
        return results;
    }

    /** Tom tat nhanh de log / API. */
    public Map<String, Object> summarize(List<ScenarioResult> results) {
        Map<String, Object> out = new LinkedHashMap<>();
        List<Map<String, Object>> list = new ArrayList<>();
        for (ScenarioResult r : results) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("labeledFraction", r.labeledFraction());
            m.put("labeledCount", r.labeledCount());
            m.put("unlabeledCount", r.unlabeledCount());
            m.put("pseudoAccepted", r.pseudoAccepted());
            m.put("pseudoRejected", r.pseudoRejected());
            m.put("baselineF1", r.baseline().f1Macro());
            m.put("baselineFpr", r.baseline().fpr());
            m.put("semiF1", r.semiSupervised().f1Macro());
            m.put("semiFpr", r.semiSupervised().fpr());
            list.add(m);
        }
        out.put("scenarios", list);
        return out;
    }

    /** Package-private de kiem thu tinh xao tron co seed cua tap con. */
    record Split(List<WekaClassificationService.TrainingSample> labeled,
                 List<WekaClassificationService.TrainingSample> unlabeled) {}

    Split stratifiedSplit(List<WekaClassificationService.TrainingSample> data, double frac) {
        // group by label
        Map<Integer, List<WekaClassificationService.TrainingSample>> byLabel = new LinkedHashMap<>();
        for (WekaClassificationService.TrainingSample s : data) {
            byLabel.computeIfAbsent(s.label, k -> new ArrayList<>()).add(s);
        }
        List<WekaClassificationService.TrainingSample> labeled = new ArrayList<>();
        List<WekaClassificationService.TrainingSample> unlabeled = new ArrayList<>();
        for (Map.Entry<Integer, List<WekaClassificationService.TrainingSample>> e : byLabel.entrySet()) {
            List<WekaClassificationService.TrainingSample> g = e.getValue();
            int nLab = (int) Math.round(g.size() * frac);
            nLab = Math.max(1, Math.min(g.size(), nLab));
            // giu it nhat 1 cho unlabeled khi frac < 1 de co pseudo pool
            if (frac < 1.0 && nLab == g.size() && g.size() > 1) nLab = g.size() - 1;
            // Xao tron co seed truoc khi cat: du lieu export thuong sap theo
            // assignment/nhan, lay "nLab phan tu dau" se chon cung mot nhom bai
            // lam -> ty le lop dung nhung phan bo nhom lech. Seed co dinh de
            // ket qua tai lap duoc.
            List<WekaClassificationService.TrainingSample> shuffled = new ArrayList<>(g);
            java.util.Collections.shuffle(shuffled, new java.util.Random(42L));
            for (int i = 0; i < shuffled.size(); i++) {
                if (i < nLab) labeled.add(shuffled.get(i));
                else unlabeled.add(shuffled.get(i));
            }
        }
        return new Split(labeled, unlabeled);
    }
}
