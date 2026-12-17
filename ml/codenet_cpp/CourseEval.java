import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Danh gia bo du lieu giao trinh moi (Data_code_url_internet) xem co train duoc khong.
 *
 * Tap moi: course/features_course.jsonl
 *   489 AI (chatgpt/claude/gemini/qwen + bo AI 50 bai) + 50 "sinh vien" (COURSE_SV)
 *   chia theo nhom bai (course-chN-pNN) -> khong bai nao o 2 phia.
 * course/features_frag.jsonl: 200 manh code gemini (khong co main), de rieng.
 *
 * So sanh voi E5 (PPA + AI that + CodeNet) da do truoc do.
 */
public class CourseEval {

    static final double FIXED = 0.50;
    static final double LOW = 0.40;

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : ".";
        File clean = new File(dir, "clean");
        File outDir = new File(dir, "out");
        File courseDir = new File(dir, "course");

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
        List<TrainMonitor.Rec> hfVal = TrainMonitor.filter(hf, "val");
        List<TrainMonitor.Rec> hfTest = TrainMonitor.filter(hf, "test");
        List<TrainMonitor.Rec> lcTest = TrainMonitor.filter(lc, "test");
        List<TrainMonitor.Rec> lcTrain = TrainMonitor.filter(lc, "train");
        List<TrainMonitor.Rec> cnTrain = new ArrayList<>(), cnTest = new ArrayList<>();
        for (TrainMonitor.Rec r : cn) {
            if (r.prefilter) continue;
            ("train".equals(r.split) ? cnTrain : cnTest).add(r);
        }

        List<TrainMonitor.Rec> courseTrain = TrainMonitor.filter(course, "train");
        List<TrainMonitor.Rec> courseVal = TrainMonitor.filter(course, "val");
        List<TrainMonitor.Rec> courseTest = TrainMonitor.filter(course, "test");
        List<TrainMonitor.Rec> fragTrain = TrainMonitor.filter(frag, "train");

        // AI-only views
        List<TrainMonitor.Rec> courseTrainSeenGen = new ArrayList<>();
        List<TrainMonitor.Rec> courseTrainHeldOut = new ArrayList<>();
        List<TrainMonitor.Rec> heldGenAll = new ArrayList<>();
        List<TrainMonitor.Rec> heldGenNewProb = new ArrayList<>();
        List<TrainMonitor.Rec> humanPPATrain = new ArrayList<>();
        List<TrainMonitor.Rec> humanSVAll = new ArrayList<>();
        for (TrainMonitor.Rec r : courseTrain) {
            if (r.label == 1 && !isHeldGen(r)) courseTrainSeenGen.add(r);
            else if (r.label == 1) courseTrainHeldOut.add(r);
        }
        for (TrainMonitor.Rec r : course) {
            if (isHeldGen(r)) {
                heldGenAll.add(r);
                if ("test".equals(r.split)) heldGenNewProb.add(r);
            }
            if (r.label == 0) humanSVAll.add(r);
        }
        for (TrainMonitor.Rec r : ppaTrain) if (r.label == 0) humanPPATrain.add(r);

        System.out.printf("PPA %d/%d/%d  HF %d/%d/%d  CodeNet %d/%d  LeetCode test %d%n",
                ppaTrain.size(), ppaVal.size(), ppaTest.size(),
                hfTrain.size(), hfVal.size(), hfTest.size(), cnTrain.size(), cnTest.size(), lcTest.size());
        System.out.printf("course: train=%d val=%d test=%d (AI train=%d, heldGen train=%d) SV human=%d frag train=%d%n",
                courseTrain.size(), courseVal.size(), courseTest.size(),
                courseTrainSeenGen.size(), courseTrainHeldOut.size(), humanSVAll.size(), fragTrain.size());

        Map<String, List<TrainMonitor.Rec>> exps = new LinkedHashMap<>();
        exps.put("E5_ppa+hf+codenet", concat(concat(ppaTrain, hfTrain), cnTrain));
        exps.put("C1_E5+course", concat(concat(concat(ppaTrain, hfTrain), cnTrain), courseTrain));
        exps.put("C2_E5+course_noGeminiQwen",
                concat(concat(concat(ppaTrain, hfTrain), cnTrain), courseTrainSeenGen));
        exps.put("C3_ppaHuman+codenet+course",
                concat(concat(concat(humanPPATrain, cnTrain), courseTrain), hfTrain));
        exps.put("C4_codenet+course", concat(cnTrain, courseTrain));
        exps.put("C5_E5+course+frag", concat(concat(concat(concat(ppaTrain, hfTrain), cnTrain),
                courseTrain), fragTrain));
        exps.put("C6_hf+codenet+course", concat(concat(hfTrain, cnTrain), courseTrain));
        exps.put("C7_E5+course+leetcodeHuman", concat(concat(concat(concat(ppaTrain, hfTrain), cnTrain),
                courseTrain), lcTrain));
        exps.put("C8_E5+courseNoGen+leetcodeHuman",
                concat(concat(concat(concat(ppaTrain, hfTrain), cnTrain), courseTrainSeenGen), lcTrain));
        List<TrainMonitor.Rec> courseAiOnly = new ArrayList<>();
        for (TrainMonitor.Rec r : courseTrain) if (r.label == 1) courseAiOnly.add(r);
        exps.put("C9_E5+courseAiOnly", concat(concat(concat(ppaTrain, hfTrain), cnTrain), courseAiOnly));
        exps.put("E6_ppa+hf+leetcode", concat(concat(ppaTrain, hfTrain), lcTrain));
        exps.put("E7_ppa+codenet+leetcode", concat(concat(ppaTrain, cnTrain), lcTrain));

        StringBuilder csv = new StringBuilder(
                "experiment,trainSize,trainAI,trainHuman,testSet,thresholdMode,threshold,n,ai,human,precision,recall,f1,fpr,auc\n");

        for (var e : exps.entrySet()) {
            String name = e.getKey();
            List<TrainMonitor.Rec> train = e.getValue();
            int ai = 0;
            for (TrainMonitor.Rec r : train) ai += r.label;
            TrainMonitor.Model m = TrainMonitor.train(train);
            System.out.printf("%n== %s (train=%d, ai=%d, features=%d)%n",
                    name, train.size(), ai, m.names.length);

            Map<String, List<TrainMonitor.Rec>> tests = new LinkedHashMap<>();
            tests.put("ppaTest", ppaTest);
            tests.put("hfTest", hfTest);
            tests.put("courseTest", courseTest);
            tests.put("heldGen", heldGenAll);
            tests.put("heldGenNewProb", heldGenNewProb);
            tests.put("svHuman", humanSVAll);
            tests.put("leetcode", lcTest);
            tests.put("codenet", cnTest);
            List<TrainMonitor.Rec> fragAll = new ArrayList<>();
            for (TrainMonitor.Rec r : frag) fragAll.add(r);
            tests.put("geminiFragments", fragAll);
            Map<String, List<TrainMonitor.Rec>> perGen = new LinkedHashMap<>();
            for (TrainMonitor.Rec r : courseTest) {
                if (r.label == 1) perGen.computeIfAbsent(r.source, k -> new ArrayList<>()).add(r);
            }
            for (var g : perGen.entrySet()) tests.put("gen:" + g.getKey().replace("COURSE_AI:", ""), g.getValue());

            double thrPpa = bestF1Threshold(score(m, ppaVal));
            double thrCourse = bestF1Threshold(score(m, courseVal));
            System.out.printf("   thr: ppaVal=%.2f courseVal=%.2f%n", thrPpa, thrCourse);

            if (name.startsWith("C7_")) {
                m.save(new File(courseDir, "model_bundle_course_c7.weka"),
                        "course-c7-" + System.currentTimeMillis());
                TrainMonitor.writePredictions(new File(courseDir, "predictions_c7_ppa_test.csv"), m, ppaTest);
                TrainMonitor.writePredictions(new File(courseDir, "predictions_c7_hf_test.csv"), m, hfTest);
                TrainMonitor.writePredictions(new File(courseDir, "predictions_c7_course_test.csv"), m, courseTest);
                TrainMonitor.writePredictions(new File(courseDir, "predictions_c7_sv_human.csv"), m, humanSVAll);
                System.out.println("   saved model_bundle_course_c7.weka + predictions");
            }

            for (var t : tests.entrySet()) {
                Scored s = score(m, t.getValue());
                report(csv, name, train.size(), ai, m, "fixed0.50", FIXED, t.getKey(), s);
                if ("ppaTest".equals(t.getKey()) || "hfTest".equals(t.getKey())) {
                    report(csv, name, train.size(), ai, m, "calPpa", thrPpa, t.getKey(), s);
                    report(csv, name, train.size(), ai, m, "calCourse", thrCourse, t.getKey(), s);
                }
            }
        }

        File f = new File(courseDir, "metrics_course.csv");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            w.write(csv.toString());
        }
        System.out.println("\nWrote " + f.getAbsolutePath());
    }

    static boolean isHeldGen(TrainMonitor.Rec r) {
        return r.source != null && (r.source.endsWith(":gemini") || r.source.endsWith(":qwen"));
    }

    // ------------------------------------------------------------ metrics
    static class Scored {
        String name;
        double[] p;
        int[] y;
        int ai, human;

        Scored(String name, List<TrainMonitor.Rec> recs) {
            this.name = name;
            this.p = new double[recs.size()];
            this.y = new int[recs.size()];
            for (int i = 0; i < recs.size(); i++) {
                this.y[i] = recs.get(i).label;
                if (this.y[i] == 1) ai++; else human++;
            }
        }
    }

    static Scored score(TrainMonitor.Model m, List<TrainMonitor.Rec> recs) throws Exception {
        Scored s = new Scored("x", recs);
        for (int i = 0; i < recs.size(); i++) s.p[i] = TrainMonitor.probAi(m, recs.get(i));
        return s;
    }

    static void report(StringBuilder csv, String name, int trainSize, int trainAI, TrainMonitor.Model m,
                       String mode, double thr, String setName, Scored s) {
        int tp = 0, fp = 0, tn = 0, fn = 0;
        for (int i = 0; i < s.p.length; i++) {
            boolean pred = s.p[i] >= thr;
            if (pred) { if (s.y[i] == 1) tp++; else fp++; }
            else { if (s.y[i] == 1) fn++; else tn++; }
        }
        double precision = (tp + fp) == 0 ? 0 : (double) tp / (tp + fp);
        double recall = s.ai == 0 ? 0 : (double) tp / s.ai;
        double f1 = (precision + recall) == 0 ? 0 : 2 * precision * recall / (precision + recall);
        double fpr = s.human == 0 ? 0 : (double) fp / s.human;
        double auc = TrainMonitor.auc(s.p, s.y);
        System.out.printf("   %-16s %-9s thr=%.2f  n=%4d(ai=%3d/h=%4d)  P=%.3f R=%.3f F1=%.3f FPR=%.3f AUC=%.3f%n",
                setName, mode, thr, s.p.length, s.ai, s.human, precision, recall, f1, fpr,
                Double.isFinite(auc) ? auc : -1);
        csv.append(name).append(',').append(trainSize).append(',').append(trainAI).append(',')
           .append(trainSize - trainAI).append(',').append(setName).append(',').append(mode).append(',')
           .append(String.format(Locale.ROOT, "%.4f", thr)).append(',')
           .append(s.p.length).append(',').append(s.ai).append(',').append(s.human).append(',')
           .append(String.format(Locale.ROOT, "%.4f", precision)).append(',')
           .append(String.format(Locale.ROOT, "%.4f", recall)).append(',')
           .append(String.format(Locale.ROOT, "%.4f", f1)).append(',')
           .append(String.format(Locale.ROOT, "%.4f", fpr)).append(',')
           .append(Double.isFinite(auc) ? String.format(Locale.ROOT, "%.4f", auc) : "").append('\n');
    }

    static double bestF1Threshold(Scored s) {
        if (s.p.length == 0) return FIXED;
        double best = FIXED, bestF1 = -1;
        for (int i = 0; i <= 100; i++) {
            double t = i / 100.0;
            int tp = 0, fp = 0, fn = 0;
            for (int j = 0; j < s.p.length; j++) {
                if (s.p[j] >= t) { if (s.y[j] == 1) tp++; else fp++; }
                else if (s.y[j] == 1) fn++;
            }
            double p = (tp + fp) == 0 ? 0 : (double) tp / (tp + fp);
            double r = (tp + fn) == 0 ? 0 : (double) tp / (tp + fn);
            double f1 = (p + r) == 0 ? 0 : 2 * p * r / (p + r);
            if (f1 > bestF1) { bestF1 = f1; best = t; }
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
