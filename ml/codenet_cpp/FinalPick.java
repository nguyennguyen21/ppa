import java.io.*;
import java.util.*;

/**
 * Chon model cuoi: chatgpt+claude (2 nguon AI sach) + human da dang
 * (PPA, AI that, CodeNet, LeetCode) + 36 file SV human (de model khong
 * gap kho voi code sinh vien 20-40 dong).
 * Kem khoang tin cay bootstrap cho test PPA 47 mau.
 */
public class FinalPick {

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : ".";
        File clean = new File(dir, "clean"), outDir = new File(dir, "out"), courseDir = new File(dir, "course");
        List<TrainMonitor.Rec> ppa = TrainMonitor.load(new File(clean, "features_clean.jsonl"));
        List<TrainMonitor.Rec> hf = TrainMonitor.load(new File(clean, "features_hf.jsonl"));
        List<TrainMonitor.Rec> lc = TrainMonitor.load(new File(outDir, "leetcode_features_new.jsonl"));
        List<TrainMonitor.Rec> cn = TrainMonitor.load(new File(outDir, "codenet_features_new.jsonl"));
        List<TrainMonitor.Rec> course = TrainMonitor.load(new File(courseDir, "features_course.jsonl"));
        List<TrainMonitor.Rec> frag = TrainMonitor.load(new File(courseDir, "features_frag.jsonl"));

        List<TrainMonitor.Rec> ppaTrain = TrainMonitor.filter(ppa, "train");
        List<TrainMonitor.Rec> ppaVal = TrainMonitor.filter(ppa, "val");
        List<TrainMonitor.Rec> ppaTest = TrainMonitor.filter(ppa, "test");
        List<TrainMonitor.Rec> hfTrain = TrainMonitor.filter(hf, "train");
        List<TrainMonitor.Rec> hfTest = TrainMonitor.filter(hf, "test");
        List<TrainMonitor.Rec> lcTrain = TrainMonitor.filter(lc, "train");
        List<TrainMonitor.Rec> lcTest = TrainMonitor.filter(lc, "test");
        List<TrainMonitor.Rec> cnTrain = new ArrayList<>();
        for (TrainMonitor.Rec r : cn) if (!r.prefilter && "train".equals(r.split)) cnTrain.add(r);

        List<TrainMonitor.Rec> courseTrain = TrainMonitor.filter(course, "train");
        List<TrainMonitor.Rec> courseTest = TrainMonitor.filter(course, "test");
        List<TrainMonitor.Rec> svTrain = new ArrayList<>(), svAll = new ArrayList<>();
        for (TrainMonitor.Rec r : course) if (r.label == 0) svAll.add(r);
        for (TrainMonitor.Rec r : courseTrain) if (r.label == 0) svTrain.add(r);

        List<TrainMonitor.Rec> aiGood = new ArrayList<>(), aiAll = new ArrayList<>();
        for (TrainMonitor.Rec r : courseTrain) {
            if (r.label != 1) continue;
            aiAll.add(r);
            if (r.source.endsWith(":chatgpt") || r.source.endsWith(":claude")) aiGood.add(r);
        }

        Map<String, List<TrainMonitor.Rec>> exps = new LinkedHashMap<>();
        List<TrainMonitor.Rec> base = CourseEval.concat(CourseEval.concat(ppaTrain, hfTrain),
                CourseEval.concat(cnTrain, lcTrain));
        exps.put("K1_ai2+sv", CourseEval.concat(CourseEval.concat(base, aiGood), svTrain));
        exps.put("K2_ai2", CourseEval.concat(base, aiGood));
        exps.put("K3_all+sv", CourseEval.concat(CourseEval.concat(base, aiAll), svTrain));

        for (var e : exps.entrySet()) {
            TrainMonitor.Model m = TrainMonitor.train(e.getValue());
            int ai = 0;
            for (TrainMonitor.Rec r : e.getValue()) ai += r.label;
            System.out.printf("%n== %s train=%d ai=%d%n", e.getKey(), e.getValue().size(), ai);

            double thr = CourseEval.bestF1Threshold(CourseEval.score(m, ppaVal));
            double[] pp = probs(m, ppaTest);
            int[] py = labels(ppaTest);
            ci("ppa recall", pp, py, 1, thr);
            ci("ppa fpr", pp, py, 0, thr);
            System.out.printf("   ppa AUC=%.3f thr=%.2f%n", TrainMonitor.auc(pp, py), thr);
            table("hfTest", m, hfTest);
            table("leetcode", m, lcTest);
            table("codenet", m, cnTrain.isEmpty() ? cnTrain : cnTest(cn));
            table("courseTest", m, courseTest);
            table("svHuman", m, svAll);
            table("geminiFrag", m, frag);

            if ("K1_ai2+sv".equals(e.getKey())) {
                m.save(new File(courseDir, "model_bundle_final_conservative.weka"),
                        "course-k1-" + System.currentTimeMillis());
                System.out.println("   saved model_bundle_final_conservative.weka");
            }
            if ("K3_all+sv".equals(e.getKey())) {
                m.save(new File(courseDir, "model_bundle_final.weka"),
                        "course-k3-" + System.currentTimeMillis());
                TrainMonitor.writePredictions(new File(courseDir, "predictions_final_ppa_test.csv"), m, ppaTest);
                TrainMonitor.writePredictions(new File(courseDir, "predictions_final_hf_test.csv"), m, hfTest);
                System.out.println("   saved model_bundle_final.weka");
            }
        }
    }

    static List<TrainMonitor.Rec> cnTest(List<TrainMonitor.Rec> cn) {
        List<TrainMonitor.Rec> out = new ArrayList<>();
        for (TrainMonitor.Rec r : cn) if (!r.prefilter && !"train".equals(r.split)) out.add(r);
        return out;
    }

    static double[] probs(TrainMonitor.Model m, List<TrainMonitor.Rec> recs) throws Exception {
        double[] p = new double[recs.size()];
        for (int i = 0; i < recs.size(); i++) p[i] = TrainMonitor.probAi(m, recs.get(i));
        return p;
    }

    static int[] labels(List<TrainMonitor.Rec> recs) {
        int[] y = new int[recs.size()];
        for (int i = 0; i < recs.size(); i++) y[i] = recs.get(i).label;
        return y;
    }

    static void table(String name, TrainMonitor.Model m, List<TrainMonitor.Rec> recs) throws Exception {
        double[] p = probs(m, recs);
        int[] y = labels(recs);
        int tp = 0, fp = 0, ai = 0;
        for (int i = 0; i < p.length; i++) if (p[i] >= 0.5) { if (y[i] == 1) tp++; else fp++; }
        for (int i = 0; i < y.length; i++) ai += y[i];
        double r = ai == 0 ? 0 : (double) tp / ai;
        double f = (p.length - ai) == 0 ? 0 : (double) fp / (p.length - ai);
        System.out.printf("   %-12s n=%4d(ai=%3d) R=%.3f FPR=%.3f%n", name, p.length, ai, r, f);
    }

    /** Bootstrap 95% CI cho recall (label=1) hoac FPR (label=0). */
    static void ci(String name, double[] p, int[] y, int label, double thr) {
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < y.length; i++) if (y[i] == label) idx.add(i);
        int n = idx.size();
        double point = 0;
        for (int i : idx) if (p[i] >= thr) point++;
        point /= n;
        Random rnd = new Random(13);
        double[] boot = new double[2000];
        for (int b = 0; b < boot.length; b++) {
            int hits = 0;
            for (int k = 0; k < n; k++) {
                int i = idx.get(rnd.nextInt(n));
                if (p[i] >= thr) hits++;
            }
            boot[b] = (double) hits / n;
        }
        Arrays.sort(boot);
        System.out.printf("   %-10s %.3f  CI95=[%.3f, %.3f] (n=%d)%n",
                name, point, boot[50], boot[1949], n);
    }
}
