package makko.dev.application.service.ml.semisupervised;

import makko.dev.application.service.ml.model.WekaClassificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Pseudo-labeling: dung model da train de du doan du lieu chua nhan,
 * chi giu cac mau co do tin cay cao, loai mau khong chac chan.
 *
 * <p>Khong ghi de nhan that; pseudo-labeled sample duoc danh dau rieng
 * (confidence) va co the gan trong so thap hon khi train.</p>
 */
public class PseudoLabelingService {

    private static final Logger log = LoggerFactory.getLogger(PseudoLabelingService.class);

    public static class PseudoResult {
        /** Cac mau duoc chap nhan (da gan nhan pseudo). */
        public final List<WekaClassificationService.TrainingSample> accepted;
        /** So mau bi loai vi khong du tin cay. */
        public final int rejected;
        /** Do tin cay cua tung mau chap nhan (cung thu tu voi accepted). */
        public final List<Double> confidences;
        public PseudoResult(List<WekaClassificationService.TrainingSample> accepted,
                            List<Double> confidences, int rejected) {
            this.accepted = accepted;
            this.confidences = confidences;
            this.rejected = rejected;
        }
        public int total() { return accepted.size() + rejected; }
    }

    /**
     * Pseudo-label bang mot scorer tra ve P(AI) in [0,1].
     * Chap nhan neu probAi >= thr (label=ai) hoac probAi <= 1-thr (label=human).
     */
    public PseudoResult pseudoLabel(Function<double[], Double> scorer,
                                   List<double[]> unlabeled, double confidenceThreshold) {
        List<WekaClassificationService.TrainingSample> accepted = new ArrayList<>();
        List<Double> confs = new ArrayList<>();
        int rejected = 0;
        if (unlabeled == null) return new PseudoResult(accepted, confs, 0);
        // Nguong tin cay phai > 0.5, neu khong hai nhanh ai/human chong lan va
        // mau "khong chac chan" co the bi gan nhan sai.
        double thr = Math.max(0.5, Math.min(1.0, confidenceThreshold));
        double low = 1.0 - thr;
        for (double[] x : unlabeled) {
            if (x == null) { rejected++; continue; }
            double pAi;
            try { pAi = scorer.apply(x); } catch (Exception e) { rejected++; continue; }
            if (Double.isNaN(pAi) || Double.isInfinite(pAi)) { rejected++; continue; }
            pAi = Math.max(0.0, Math.min(1.0, pAi));
            int label;
            double conf;
            if (pAi >= thr) {
                label = 1; conf = pAi;
            } else if (pAi <= low) {
                label = 0; conf = 1.0 - pAi;
            } else {
                rejected++;
                continue;
            }
            accepted.add(new WekaClassificationService.TrainingSample(label, x.clone()));
            confs.add(conf);
        }
        log.info("Pseudo-labeling: total={}, accepted={}, rejected={}, threshold={}",
                unlabeled.size(), accepted.size(), rejected, thr);
        return new PseudoResult(accepted, confs, rejected);
    }

    /** Tien ich: scorer tu WekaClassificationService (model baseline cua he thong). */
    public PseudoResult pseudoLabel(WekaClassificationService model,
                                   List<double[]> unlabeled, double confidenceThreshold) {
        return pseudoLabel(x -> model.predict(x).probAi, unlabeled, confidenceThreshold);
    }

    /** Tien ich: scorer tu RfModel. */
    public PseudoResult pseudoLabel(RfModel model,
                                   List<double[]> unlabeled, double confidenceThreshold) {
        return pseudoLabel(model::probAi, unlabeled, confidenceThreshold);
    }
}
