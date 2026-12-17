import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Thi nghiem: them dataset leetcode-codegen-cpp (code nguoi viet, label human)
 * vao tap train cua PPA va do xem co lam tang nhan dien AI khong.
 *
 *   E2  = PPA train + CodeNet train            (mo hinh tot nhat hien tai)
 *   E4a = E2 + 1.000 LeetCode train
 *   E4b = E2 + toan bo LeetCode train (3.015)
 *   E5  = PPA train + toan bo LeetCode train   (khong CodeNet)
 *
 * Do tren: PPA test 34 mau, PPA test da khu ro ri (bo mau co ban gan-trung trong train),
 *          LeetCode test 729 mau (deu la human -> do FPR), CodeNet test 279 mau.
 */
public class LeetcodeTrain {

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : ".";
        File out = new File(dir, "out");

        List<TrainMonitor.Rec> ppa = TrainMonitor.load(new File(out, "ppa_features_new.jsonl"));
        List<TrainMonitor.Rec> code = TrainMonitor.load(new File(out, "codenet_features_new.jsonl"));
        List<TrainMonitor.Rec> lc = TrainMonitor.load(new File(out, "leetcode_features_new.jsonl"));
        Set<String> leaked = readIds(new File(out, "ppa_test_leaked_ids.txt"));

        List<TrainMonitor.Rec> ppaTrain = TrainMonitor.filter(ppa, "train");
        List<TrainMonitor.Rec> ppaTest = TrainMonitor.filter(ppa, "test");
        List<TrainMonitor.Rec> ppaTestClean = new ArrayList<>();
        for (TrainMonitor.Rec r : ppaTest) if (!leaked.contains(r.id)) ppaTestClean.add(r);
        List<TrainMonitor.Rec> codeTrain = new ArrayList<>(), codeTest = new ArrayList<>();
        for (TrainMonitor.Rec r : code) {
            if (r.prefilter) continue;
            ("train".equals(r.split) ? codeTrain : codeTest).add(r);
        }
        List<TrainMonitor.Rec> lcTrain = TrainMonitor.filter(lc, "train");
        List<TrainMonitor.Rec> lcTest = TrainMonitor.filter(lc, "test");

        System.out.printf("PPA train/test=%d/%d (clean test %d), CodeNet=%d/%d, LeetCode=%d/%d%n",
                ppaTrain.size(), ppaTest.size(), ppaTestClean.size(),
                codeTrain.size(), codeTest.size(), lcTrain.size(), lcTest.size());

        List<TrainMonitor.Rec> e2 = new ArrayList<>(ppaTrain);
        e2.addAll(codeTrain);

        Map<String, List<TrainMonitor.Rec>> trains = new LinkedHashMap<>();
        trains.put("E2_ppa+codenet", e2);
        trains.put("E4a_+leetcode1000", concat(e2, take(lcTrain, 1000)));
        trains.put("E4b_+leetcode_all", concat(e2, lcTrain));
        trains.put("E5_ppa+leetcode_all", concat(ppaTrain, lcTrain));
        trains.put("E6_ppa_only", ppaTrain);

        StringBuilder csv = new StringBuilder(
                "experiment,trainSize,features,testSet,n,ai,human,strictAcc,coverage,precisionAi,recallAi,f1Ai,fpr,recallHuman,auc\n");
        for (var entry : trains.entrySet()) {
            String name = entry.getKey();
            List<TrainMonitor.Rec> trainSet = entry.getValue();
            TrainMonitor.Model m = TrainMonitor.train(trainSet);
            System.out.println("\n== " + name + " (train=" + trainSet.size() + ", features=" + m.names.length + ")");
            report(csv, name, trainSet, m, "ppaTest", ppaTest);
            report(csv, name, trainSet, m, "ppaTestClean", ppaTestClean);
            report(csv, name, trainSet, m, "leetcodeTest", lcTest);
            report(csv, name, trainSet, m, "codenetTest", codeTest);
        }
        write(new File(out, "metrics_leetcode.csv"), csv.toString());
        System.out.println("\nWrote " + new File(out, "metrics_leetcode.csv").getAbsolutePath());
    }

    static void report(StringBuilder csv, String name, List<TrainMonitor.Rec> train,
                       TrainMonitor.Model m, String testName, List<TrainMonitor.Rec> test) throws Exception {
        TrainMonitor.Metrics k = TrainMonitor.evaluate(m, test);
        System.out.println("  " + String.format("%-14s", testName) + " " + k);
        csv.append(name).append(',').append(train.size()).append(',').append(m.names.length).append(',')
           .append(testName).append(',').append(k.n).append(',').append(k.pos).append(',').append(k.neg)
           .append(',').append(k.strictAccuracy).append(',').append(k.coverage).append(',')
           .append(k.precisionAi).append(',').append(k.recallAi).append(',').append(k.f1Ai).append(',')
           .append(k.fpr).append(',').append(k.recallHuman).append(',')
           .append(Double.isFinite(k.auc) ? k.auc : "").append('\n');
    }

    static List<TrainMonitor.Rec> concat(List<TrainMonitor.Rec> a, List<TrainMonitor.Rec> b) {
        List<TrainMonitor.Rec> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }

    /** Lay n mau trai deu tren danh sach (on dinh, khong dung random). */
    static List<TrainMonitor.Rec> take(List<TrainMonitor.Rec> in, int n) {
        if (in.size() <= n) return in;
        List<TrainMonitor.Rec> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(in.get((int) ((long) i * in.size() / n)));
        return out;
    }

    static Set<String> readIds(File f) throws IOException {
        Set<String> ids = new HashSet<>();
        if (!f.exists()) return ids;
        for (String line : java.nio.file.Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
            if (!line.isBlank()) ids.add(line.trim());
        }
        return ids;
    }

    static void write(File f, String content) throws IOException {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            w.write(content);
        }
    }
}
