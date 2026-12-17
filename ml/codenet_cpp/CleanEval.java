import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Danh gia lai tren tap PPA da lam sach (nhom theo sinh vien + skeleton),
 * va do xem du lieu AI THAT (ChatGPT-4/3.5) co giup ich khong.
 *
 * Tap:
 *   PPA clean   : 239 mau, chia train/val/test theo nhom, khong ro ri.
 *   HF          : 1.065 AI (ChatGPT-4/3.5) + 1.402 human (CodeNet), chia theo problem_id.
 *   CodeNet     : 1.500 human da loc truoc do (nguon human da dang).
 *   LeetCode    : 3.744 human (chi dung lam negative).
 *
 * Moi mo hinh duoc do o 2 nguong:
 *   0,50  = nguong dang chay trong san pham
 *   cal   = nguong toi uu F1 tren tap VALIDATION (khong phai test)
 */
public class CleanEval {

    static final double FIXED = 0.50;
    static final double LOW = 0.40;

    static class M {
        int n, ai, human, tp, fp, tn, fn, unc;
        double acc, strict, cover, precision, recall, f1, fpr, auc;

        @Override
        public String toString() {
            return String.format(Locale.ROOT,
                    "n=%d(ai=%d/h=%d) acc=%.3f strict=%.3f cover=%.3f P=%.3f R=%.3f F1=%.3f FPR=%.3f AUC=%.3f"
                            + " [tp=%d fp=%d tn=%d fn=%d unc=%d]",
                    n, ai, human, acc, strict, cover, precision, recall, f1, fpr,
                    Double.isFinite(auc) ? auc : -1, tp, fp, tn, fn, unc);
        }
    }

    static class Scored {
        String name;
        double[] p;
        int[] y;
        int ai, human;

        Scored(String name, List<TrainMonitor.Rec> recs) throws Exception {
            this.name = name;
            this.p = new double[recs.size()];
            this.y = new int[recs.size()];
            for (int i = 0; i < recs.size(); i++) {
                this.y[i] = recs.get(i).label;
                if (this.y[i] == 1) ai++; else human++;
            }
        }
    }

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : ".";
        File clean = new File(dir, "clean");
        File outDir = new File(dir, "out");

        List<TrainMonitor.Rec> ppa = TrainMonitor.load(new File(clean, "features_clean.jsonl"));
        List<TrainMonitor.Rec> hf = TrainMonitor.load(new File(clean, "features_hf.jsonl"));
        List<TrainMonitor.Rec> lc = TrainMonitor.load(new File(outDir, "leetcode_features_new.jsonl"));
        List<TrainMonitor.Rec> cn = TrainMonitor.load(new File(outDir, "codenet_features_new.jsonl"));

        List<TrainMonitor.Rec> ppaTrain = TrainMonitor.filter(ppa, "train");
        List<TrainMonitor.Rec> ppaVal = TrainMonitor.filter(ppa, "val");
        List<TrainMonitor.Rec> ppaTest = TrainMonitor.filter(ppa, "test");
        List<TrainMonitor.Rec> hfTrain = TrainMonitor.filter(hf, "train");
        List<TrainMonitor.Rec> hfVal = TrainMonitor.filter(hf, "val");
        List<TrainMonitor.Rec> hfTest = TrainMonitor.filter(hf, "test");
        List<TrainMonitor.Rec> lcTest = TrainMonitor.filter(lc, "test");
        List<TrainMonitor.Rec> lcTrain = TrainMonitor.filter(lc, "train");
        List<TrainMonitor.Rec> cnTrain = new ArrayList<>(), cnTest = new ArrayList<>();
        for (TrainMonitor.Rec r : cn) {
            if (r.prefilter) continue;
            ("train".equals(r.split) ? cnTrain : cnTest).add(r);
        }

        System.out.printf("PPA %d/%d/%d (train/val/test), HF %d/%d/%d, CodeNet %d/%d, LeetCode %d/%d%n",
                ppaTrain.size(), ppaVal.size(), ppaTest.size(),
                hfTrain.size(), hfVal.size(), hfTest.size(),
                cnTrain.size(), cnTest.size(), lcTrain.size(), lcTest.size());

        Map<String, List<TrainMonitor.Rec>> exps = new LinkedHashMap<>();
        exps.put("E1_ppa_clean", ppaTrain);
        exps.put("E2_ppa+codenet", concat(ppaTrain, cnTrain));
        exps.put("E3_ppa+hf", concat(ppaTrain, hfTrain));
        exps.put("E4_hf_only", hfTrain);
        exps.put("E5_ppa+hf+codenet", concat(concat(ppaTrain, hfTrain), cnTrain));
        exps.put("E6_ppa+hf+leetcode", concat(concat(ppaTrain, hfTrain), lcTrain));
        exps.put("E7_ppa+codenet+leetcode", concat(concat(ppaTrain, cnTrain), lcTrain));

        StringBuilder csv = new StringBuilder(
                "experiment,features,trainSize,thresholdMode,threshold,testSet,n,ai,human,acc,strictAcc,coverage,precision,recall,f1,fpr,auc\n");

        for (var e : exps.entrySet()) {
            String name = e.getKey();
            List<TrainMonitor.Rec> train = e.getValue();
            TrainMonitor.Model m = TrainMonitor.train(train);

            Scored ppaT = score(m, "ppaTest", ppaTest);
            Scored hfT = score(m, "hfTest", hfTest);
            Scored lcT = score(m, "lcTest_human", lcTest);
            Scored cnT = score(m, "codenetTest_human", cnTest);
            Scored ppaV = score(m, "ppaVal", ppaVal);
            Scored hfV = score(m, "hfVal", hfVal);

            double thrPpa = bestF1Threshold(ppaV);
            double thrPpaFpr5 = thresholdAtFpr(ppaV, 0.05);
            double thrHf = bestF1Threshold(hfV);
            double thrHfFpr5 = thresholdAtFpr(hfV, 0.05);

            System.out.printf("%n== %s (train=%d, features=%d) thrPpa=%.3f thrPpa@FPR5=%.3f thrHf=%.3f%n",
                    name, train.size(), m.names.length, thrPpa, thrPpaFpr5, thrHf);

            report(csv, name, train.size(), m, "fixed0.50", FIXED, ppaT);
            report(csv, name, train.size(), m, "calPpa", thrPpa, ppaT);
            report(csv, name, train.size(), m, "calPpa@FPR5", thrPpaFpr5, ppaT);
            report(csv, name, train.size(), m, "fixed0.50", FIXED, hfT);
            report(csv, name, train.size(), m, "calHf", thrHf, hfT);
            report(csv, name, train.size(), m, "calHf@FPR5", thrHfFpr5, hfT);
            report(csv, name, train.size(), m, "fixed0.50", FIXED, lcT);
            report(csv, name, train.size(), m, "fixed0.50", FIXED, cnT);
        }

        File f = new File(clean, "metrics_clean.csv");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            w.write(csv.toString());
        }
        System.out.println("\nWrote " + f.getAbsolutePath());
    }

    static Scored score(TrainMonitor.Model m, String name, List<TrainMonitor.Rec> recs) throws Exception {
        Scored s = new Scored(name, recs);
        for (int i = 0; i < recs.size(); i++) s.p[i] = TrainMonitor.probAi(m, recs.get(i));
        return s;
    }

    static void report(StringBuilder csv, String name, int trainSize, TrainMonitor.Model m,
                       String mode, double thr, Scored s) {
        M k = eval(s, thr);
        System.out.printf("  %-10s thr=%.3f %-18s %s%n", mode, thr, s.name, k);
        csv.append(name).append(',').append(m.names.length).append(',').append(trainSize).append(',')
           .append(mode).append(',').append(String.format(Locale.ROOT, "%.4f", thr)).append(',')
           .append(s.name).append(',').append(k.n).append(',').append(k.ai).append(',').append(k.human).append(',')
           .append(k.acc).append(',').append(k.strict).append(',').append(k.cover).append(',')
           .append(k.precision).append(',').append(k.recall).append(',').append(k.f1).append(',')
           .append(k.fpr).append(',').append(Double.isFinite(k.auc) ? k.auc : "").append('\n');
    }

    static M eval(Scored s, double thr) {
        M k = new M();
        k.n = s.p.length;
        k.ai = s.ai;
        k.human = s.human;
        for (int i = 0; i < s.p.length; i++) {
            if (s.p[i] >= thr) {
                if (s.y[i] == 1) k.tp++; else k.fp++;
            } else if (s.p[i] >= LOW) {
                k.unc++;
            } else {
                if (s.y[i] == 1) k.fn++; else k.tn++;
            }
        }
        int correct = k.tp + k.tn;
        int decided = k.tp + k.fp + k.tn + k.fn;
        k.acc = decided == 0 ? 0 : (double) correct / decided;
        k.strict = (double) correct / Math.max(1, k.n);
        k.cover = (double) decided / Math.max(1, k.n);
        k.precision = (k.tp + k.fp) == 0 ? 0 : (double) k.tp / (k.tp + k.fp);
        k.recall = k.ai == 0 ? 0 : (double) k.tp / k.ai;
        k.f1 = (k.precision + k.recall) == 0 ? 0 : 2 * k.precision * k.recall / (k.precision + k.recall);
        k.fpr = k.human == 0 ? 0 : (double) k.fp / k.human;
        k.auc = TrainMonitor.auc(s.p, s.y);
        return k;
    }

    static double bestF1Threshold(Scored s) {
        if (s.p.length == 0) return FIXED;
        double best = FIXED, bestF1 = -1;
        for (int i = 0; i <= 100; i++) {
            double t = i / 100.0;
            M k = eval(s, t);
            double f1 = k.precision + k.recall == 0 ? 0 : 2 * k.precision * k.recall / (k.precision + k.recall);
            if (f1 > bestF1) { bestF1 = f1; best = t; }
        }
        return best;
    }

    /** Nguong thap nhat sao cho FPR tren validation <= maxFpr (FPR giam khi nguong tang). */
    static double thresholdAtFpr(Scored s, double maxFpr) {
        double best = FIXED;
        for (int i = 100; i >= 0; i--) {
            double t = i / 100.0;
            M k = eval(s, t);
            if (k.fpr <= maxFpr) best = t;
            else break;
        }
        return best;
    }

    static List<TrainMonitor.Rec> concat(List<TrainMonitor.Rec> a, List<TrainMonitor.Rec> b) {
        List<TrainMonitor.Rec> out = new ArrayList<>(a.size() + b.size());
        out.addAll(a);
        out.addAll(b);
        return out;
    }
}
