import java.io.*;
import java.util.*;

/**
 * Do model cap file (bundle ung vien) theo do dai code, de biet co an toan voi
 * bai sinh vien ngan 20-60 dong khong (lo hong lon nhat hien nay).
 *
 * Dung: java SubsetEval <bundle.weka> <dir codenet_cpp>
 */
public class SubsetEval {

    public static void main(String[] args) throws Exception {
        File bundle = new File(args[0]);
        File dir = new File(args.length > 1 ? args[1] : ".");

        Object[] o = (Object[]) weka.core.SerializationHelper.read(bundle.getAbsolutePath());
        TrainMonitor.Model m = new TrainMonitor.Model();
        m.baselineModel = (weka.classifiers.trees.RandomForest) o[0];
        m.finalModel = (weka.classifiers.trees.RandomForest) o[1];
        m.ensembleModel = (weka.classifiers.trees.RandomForest) o[2];
        m.names = (String[]) o[3];
        m.header = (weka.core.Instances) o[4];
        System.out.printf("bundle=%s features=%d thr=0.50%n", bundle.getName(), m.names.length);

        List<TrainMonitor.Rec> cn = TrainMonitor.load(new File(dir, "out/codenet_features_new.jsonl"));
        List<TrainMonitor.Rec> lc = TrainMonitor.load(new File(dir, "out/leetcode_features_new.jsonl"));
        List<TrainMonitor.Rec> hf = TrainMonitor.load(new File(dir, "clean/features_hf.jsonl"));
        List<TrainMonitor.Rec> course = TrainMonitor.load(new File(dir, "course/features_course.jsonl"));

        List<TrainMonitor.Rec> cnTest = new ArrayList<>(), cnHuman = new ArrayList<>();
        for (TrainMonitor.Rec r : cn) {
            if (r.prefilter) continue;
            if ("test".equals(r.split)) cnTest.add(r);
            if (!"train".equals(r.split)) cnHuman.add(r);
        }
        List<TrainMonitor.Rec> lcTest = TrainMonitor.filter(lc, "test");
        List<TrainMonitor.Rec> hfTest = TrainMonitor.filter(hf, "test");
        List<TrainMonitor.Rec> svAll = new ArrayList<>();
        for (TrainMonitor.Rec r : course) if (r.label == 0) svAll.add(r);

        System.out.printf("%n%-34s %6s %6s %6s %6s%n", "tap (lineCount)", "<=30", "31-60", "61-120", ">120");
        buckets("CodeNet human (test)", m, cnTest, false);
        buckets("LeetCode human (test)", m, lcTest, false);
        buckets("SV human (all 50)", m, svAll, false);
        buckets("HF AI that (test)", m, onlyAi(hfTest), true);
        buckets("course AI (test)", m, onlyAi(TrainMonitor.filter(course, "test")), true);
    }

    static List<TrainMonitor.Rec> onlyAi(List<TrainMonitor.Rec> in) {
        List<TrainMonitor.Rec> out = new ArrayList<>();
        for (TrainMonitor.Rec r : in) if (r.label == 1) out.add(r);
        return out;
    }

    static void buckets(String name, TrainMonitor.Model m, List<TrainMonitor.Rec> recs, boolean ai)
            throws Exception {
        int[] idx = {0, 1, 2, 3};
        int[][] cnt = new int[4][2]; // [bucket][hit,total]
        for (TrainMonitor.Rec r : recs) {
            double lc = r.f.getOrDefault("lineCount", 0.0);
            int b = lc <= 30 ? 0 : lc <= 60 ? 1 : lc <= 120 ? 2 : 3;
            cnt[b][1]++;
            if (TrainMonitor.probAi(m, r) >= 0.5) cnt[b][0]++;
        }
        StringBuilder sb = new StringBuilder(String.format("%-34s", name));
        for (int b : idx) {
            String cell = cnt[b][1] == 0 ? "-" : String.format("%.0f%%", 100.0 * cnt[b][0] / cnt[b][1]);
            sb.append(String.format(" %6s", cell));
        }
        System.out.println(sb + (ai ? "  (recall)" : "  (FPR)"));
        StringBuilder n = new StringBuilder(String.format("%-34s", "  so mau"));
        for (int b : idx) n.append(String.format(" %6d", cnt[b][1]));
        System.out.println(n);
    }
}
