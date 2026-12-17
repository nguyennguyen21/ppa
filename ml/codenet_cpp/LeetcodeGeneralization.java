import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Do kha nang tach "AI cua PPA" khoi "code nguoi KHONG phai bai nop sinh vien"
 * (LeetCode / CodeNet). Day moi la cau hoi that khi deploy.
 *
 * Metric:
 *  - aucVA: AUC phan biet 17 mau AI (PPA test) voi 729 mau LeetCode (human)
 *  - tpr@1%: ti le AI bi bat khi chi cho phep 1% code nguoi bi bao nham
 *  - recall@0.5 / fpr@0.5: van hanh voi nguong hien tai
 */
public class LeetcodeGeneralization {

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : ".";
        File out = new File(dir, "out");

        List<TrainMonitor.Rec> ppa = TrainMonitor.load(new File(out, "ppa_features_new.jsonl"));
        List<TrainMonitor.Rec> code = TrainMonitor.load(new File(out, "codenet_features_new.jsonl"));
        List<TrainMonitor.Rec> lc = TrainMonitor.load(new File(out, "leetcode_features_new.jsonl"));

        List<TrainMonitor.Rec> ppaTrain = TrainMonitor.filter(ppa, "train");
        List<TrainMonitor.Rec> ppaAiTest = new ArrayList<>();
        for (TrainMonitor.Rec r : TrainMonitor.filter(ppa, "test")) if (r.label == 1) ppaAiTest.add(r);
        List<TrainMonitor.Rec> codeTrain = new ArrayList<>(), codeTest = new ArrayList<>();
        for (TrainMonitor.Rec r : code) {
            if (r.prefilter) continue;
            ("train".equals(r.split) ? codeTrain : codeTest).add(r);
        }
        List<TrainMonitor.Rec> lcTrain = TrainMonitor.filter(lc, "train");
        List<TrainMonitor.Rec> lcTest = TrainMonitor.filter(lc, "test");

        List<TrainMonitor.Rec> e2 = new ArrayList<>(ppaTrain);
        e2.addAll(codeTrain);

        Map<String, List<TrainMonitor.Rec>> trains = new LinkedHashMap<>();
        trains.put("E2_ppa+codenet", e2);
        trains.put("E4a_+leetcode1000", concat(e2, take(lcTrain, 1000)));
        trains.put("E4b_+leetcode_all", concat(e2, lcTrain));
        trains.put("E5_ppa+leetcode_all", concat(ppaTrain, lcTrain));
        trains.put("E6_ppa_only", ppaTrain);

        StringBuilder csv = new StringBuilder(
                "experiment,features,aucAI_vs_LC,aucAI_vs_CodeNet,recallAtFprLC1,recallAtFprCodeNet1,recallAt05,fprLCAt05,fprCodeNetAt05\n");
        for (var entry : trains.entrySet()) {
            String name = entry.getKey();
            TrainMonitor.Model m = TrainMonitor.train(entry.getValue());

            double[] aiScores = scores(m, ppaAiTest);
            double[] lcScores = scores(m, lcTest);
            double[] codeScores = scores(m, codeTest);
            double aucLc = TrainMonitor.auc(concatScores(aiScores, lcScores), labels(aiScores.length, lcScores.length));
            double aucCode = TrainMonitor.auc(concatScores(aiScores, codeScores), labels(aiScores.length, codeScores.length));
            double tpr = tprAtFpr(aiScores, lcScores, 0.01);
            double tprCode = tprAtFpr(aiScores, codeScores, 0.01);
            double recall = share(aiScores, 0.5);
            double fprLc = share(lcScores, 0.5);
            double fprCode = share(codeScores, 0.5);

            System.out.printf(Locale.ROOT,
                    "%-22s feat=%2d aucAIvsLC=%.4f aucAIvsCodeNet=%.4f "
                            + "recall@FPRlc1%%=%.3f recall@FPRcode1%%=%.3f recall@0.5=%.3f "
                            + "fprLC@0.5=%.4f fprCodeNet@0.5=%.4f%n",
                    name, m.names.length, aucLc, aucCode, tpr, tprCode, recall, fprLc, fprCode);
            csv.append(name).append(',').append(m.names.length).append(',')
               .append(round(aucLc)).append(',').append(round(aucCode)).append(',')
               .append(round(tpr)).append(',').append(round(tprCode)).append(',').append(round(recall)).append(',')
               .append(round(fprLc)).append(',').append(round(fprCode)).append('\n');
        }
        try (Writer w = new OutputStreamWriter(
                new FileOutputStream(new File(out, "metrics_leetcode_generalization.csv")), StandardCharsets.UTF_8)) {
            w.write(csv.toString());
        }
        System.out.println("Wrote metrics_leetcode_generalization.csv");
    }

    static double[] scores(TrainMonitor.Model m, List<TrainMonitor.Rec> recs) throws Exception {
        double[] s = new double[recs.size()];
        for (int i = 0; i < recs.size(); i++) s[i] = TrainMonitor.probAi(m, recs.get(i));
        return s;
    }

    static double[] concatScores(double[] a, double[] b) {
        double[] c = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, c, a.length, b.length);
        return c;
    }

    static int[] labels(int pos, int neg) {
        int[] y = new int[pos + neg];
        Arrays.fill(y, 0, pos, 1);
        return y;
    }

    static double share(double[] s, double threshold) {
        int n = 0;
        for (double v : s) if (v >= threshold) n++;
        return (double) n / Math.max(1, s.length);
    }

    /** TPR lon nhat khi FPR <= maxFpr (nguong lay tu phan bo diem cua code nguoi). */
    static double tprAtFpr(double[] ai, double[] human, double maxFpr) {
        double[] h = human.clone();
        Arrays.sort(h);
        int idx = (int) Math.ceil((1.0 - maxFpr) * h.length) - 1;
        idx = Math.max(0, Math.min(h.length - 1, idx));
        double threshold = idx + 1 < h.length ? (h[idx] + h[idx + 1]) / 2.0 : h[idx];
        return share(ai, threshold);
    }

    static double round(double v) {
        return Double.isFinite(v) ? Math.round(v * 10000.0) / 10000.0 : -1.0;
    }

    static List<TrainMonitor.Rec> concat(List<TrainMonitor.Rec> a, List<TrainMonitor.Rec> b) {
        List<TrainMonitor.Rec> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }

    static List<TrainMonitor.Rec> take(List<TrainMonitor.Rec> in, int n) {
        if (in.size() <= n) return in;
        List<TrainMonitor.Rec> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(in.get((int) ((long) i * in.size() / n)));
        return out;
    }
}
