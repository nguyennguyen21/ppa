import java.io.*;
import java.util.*;

/**
 * Thí nghiệm hẹp: chỉ dùng 1-2 nguồn AI "chất lượng" (chatgpt/claude) + human
 * (PPA + AI thật + CodeNet + LeetCode) để xem có cần cả 4 nguồn không.
 */
public class CourseEvalSmall {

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
        List<TrainMonitor.Rec> ppaTest = TrainMonitor.filter(ppa, "test");
        List<TrainMonitor.Rec> hfTrain = TrainMonitor.filter(hf, "train");
        List<TrainMonitor.Rec> hfTest = TrainMonitor.filter(hf, "test");
        List<TrainMonitor.Rec> lcTrain = TrainMonitor.filter(lc, "train");
        List<TrainMonitor.Rec> lcTest = TrainMonitor.filter(lc, "test");
        List<TrainMonitor.Rec> cnTrain = new ArrayList<>();
        for (TrainMonitor.Rec r : cn) if (!r.prefilter && "train".equals(r.split)) cnTrain.add(r);

        List<TrainMonitor.Rec> courseTest = TrainMonitor.filter(course, "test");
        List<TrainMonitor.Rec> svHuman = new ArrayList<>();
        for (TrainMonitor.Rec r : course) if (r.label == 0) svHuman.add(r);

        Map<String, List<TrainMonitor.Rec>> exps = new LinkedHashMap<>();
        List<TrainMonitor.Rec> human = CourseEval.concat(CourseEval.concat(ppaTrain, hfTrain),
                CourseEval.concat(cnTrain, lcTrain));
        exps.put("S1_chatgpt+claude", CourseEval.concat(human, pick(course, "chatgpt", "claude")));
        exps.put("S2_chatgpt_el", CourseEval.concat(human, pick(course, "chatgpt")));
        exps.put("S3_claude_el", CourseEval.concat(human, pick(course, "claude")));

        for (var e : exps.entrySet()) {
            TrainMonitor.Model m = TrainMonitor.train(e.getValue());
            int ai = 0;
            for (TrainMonitor.Rec r : e.getValue()) ai += r.label;
            System.out.printf("%n== %s train=%d ai=%d features=%d%n", e.getKey(), e.getValue().size(), ai, m.names.length);
            show("ppaTest", m, ppaTest);
            show("hfTest", m, hfTest);
            show("courseTestAI", m, onlyAi(courseTest));
            show("svHuman", m, svHuman);
            show("leetcode", m, lcTest);
            show("geminiFrag", m, frag);
        }
    }

    static List<TrainMonitor.Rec> pick(List<TrainMonitor.Rec> course, String... gens) {
        List<TrainMonitor.Rec> out = new ArrayList<>();
        for (TrainMonitor.Rec r : course) {
            if ("train".equals(r.split) && r.label == 1)
                for (String g : gens) if (r.source.endsWith(":" + g)) out.add(r);
        }
        return out;
    }

    static List<TrainMonitor.Rec> onlyAi(List<TrainMonitor.Rec> in) {
        List<TrainMonitor.Rec> out = new ArrayList<>();
        for (TrainMonitor.Rec r : in) if (r.label == 1) out.add(r);
        return out;
    }

    static void show(String name, TrainMonitor.Model m, List<TrainMonitor.Rec> recs) throws Exception {
        double[] p = new double[recs.size()];
        int[] y = new int[recs.size()];
        int ai = 0;
        for (int i = 0; i < recs.size(); i++) {
            p[i] = TrainMonitor.probAi(m, recs.get(i));
            y[i] = recs.get(i).label;
            ai += y[i];
        }
        int tp = 0, fp = 0;
        for (int i = 0; i < p.length; i++) if (p[i] >= 0.5) { if (y[i] == 1) tp++; else fp++; }
        double rec = ai == 0 ? 0 : (double) tp / ai;
        double fpr = (p.length - ai) == 0 ? 0 : (double) fp / (p.length - ai);
        double auc = TrainMonitor.auc(p, y);
        System.out.printf("   %-14s n=%4d(ai=%3d) R=%.3f FPR=%.3f AUC=%.3f%n",
                name, p.length, ai, rec, fpr, Double.isFinite(auc) ? auc : -1);
    }
}
