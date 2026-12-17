import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import weka.classifiers.trees.RandomForest;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instance;
import weka.core.Instances;
import weka.core.SerializationHelper;

/**
 * Train + giam sat chat luong mau bang CHINH cau hinh Weka cua he thong PPA
 * (RandomForest 500 seed 42 + 250 seed 7, trung binh xac suat, nguong 0.50,
 * vung "chua chac chan" [0.40, 0.50)).
 *
 * Che do:
 *   E0  PPA cu  : feature snapshot cu trong presentation/Data/data.json
 *   E1  PPA moi : feature tinh lai bang ma nguon hien tai (sau khi sua loi)
 *   E2  PPA+CodeNet (feature moi)
 *   E3  E2 + loai mau bi giam sat phat hien sai (quarantine, khong xoa file)
 *
 * Output: out/metrics.json, out/oof_<exp>.csv, out/quarantine.json,
 *         out/model_bundle_codenet_cpp.weka (khong ghi de model dang chay).
 */
public class TrainMonitor {

    static final double THRESHOLD = 0.50;
    static final double UNCERTAIN_LOW = 0.40;
    static final ObjectMapper MAPPER = new ObjectMapper();

    static class Rec {
        String id, source, group, split;
        int label;
        boolean prefilter, shortCode;
        Map<String, Double> f = new LinkedHashMap<>();
    }

    static class Metrics {
        int n, pos, neg;
        double accuracy, strictAccuracy, coverage;
        double precisionAi, recallAi, f1Ai, fpr, recallHuman, auc;
        int tp, fp, tn, fn, uncertain;

        @Override
        public String toString() {
            return String.format(Locale.ROOT,
                    "n=%d(ai=%d/human=%d) acc=%.3f strict=%.3f cover=%.3f auc=%.3f "
                            + "P=%.3f R=%.3f F1=%.3f FPR=%.3f recallHuman=%.3f "
                            + "[tp=%d fp=%d tn=%d fn=%d unc=%d]",
                    n, pos, neg, accuracy, strictAccuracy, coverage, auc,
                    precisionAi, recallAi, f1Ai, fpr, recallHuman, tp, fp, tn, fn, uncertain);
        }
    }

    public static void main(String[] args) throws Exception {
        String dir = (args.length > 0) ? args[0]
                : new File(TrainMonitor.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                    .getParentFile().getParentFile().getPath();
        File out = new File(dir, "out");
        out.mkdirs();

        List<Rec> ppaOld = load(new File(out, "ppa_features_old.jsonl"));
        List<Rec> ppaNew = load(new File(out, "ppa_features_new.jsonl"));
        List<Rec> codeNew = load(new File(out, "codenet_features_new.jsonl"));
        System.out.printf("loaded: ppaOld=%d ppaNew=%d codeNet=%d%n", ppaOld.size(), ppaNew.size(), codeNew.size());

        // Loai mau da bi chan tu buoc tien loc + gan split cho CodeNet
        List<String> prefiltered = new ArrayList<>();
        List<Rec> code = new ArrayList<>();
        for (Rec r : codeNew) {
            if (r.prefilter) { prefiltered.add(r.id); continue; }
            if (r.split == null || r.split.isBlank()) {
                int h = Math.floorMod(stableHash(r.group), 100);
                r.split = h < 20 ? "test" : "train";
            }
            code.add(r);
        }

        List<Rec> ppaTrainOld = filter(ppaOld, "train"), ppaTestOld = filter(ppaOld, "test");
        List<Rec> ppaTrainNew = filter(ppaNew, "train"), ppaTestNew = filter(ppaNew, "test");
        List<Rec> codeTrain = filterCode(code, "train"), codeTest = filterCode(code, "test");
        System.out.printf("ppa train/test old=%d/%d new=%d/%d; codenet train/test=%d/%d%n",
                ppaTrainOld.size(), ppaTestOld.size(), ppaTrainNew.size(), ppaTestNew.size(),
                codeTrain.size(), codeTest.size());

        ObjectNode root = MAPPER.createObjectNode();
        root.put("generatedAt", new Date().toString());
        root.put("threshold", THRESHOLD);
        root.put("uncertainLow", UNCERTAIN_LOW);
        root.put("prefilteredCount", prefiltered.size());
        root.set("prefilteredIds", MAPPER.valueToTree(prefiltered));

        // ---- E0: feature cu ----
        Model m0 = train(ppaTrainOld);
        Metrics t0 = evaluate(m0, ppaTestOld);
        root.set("E0_ppa_old_features", toJson(t0, m0));
        System.out.println("E0 PPA-old  : " + t0);

        // ---- E1: feature moi ----
        Model m1 = train(ppaTrainNew);
        Metrics t1 = evaluate(m1, ppaTestNew);
        root.set("E1_ppa_fixed_features", toJson(t1, m1));
        System.out.println("E1 PPA-fixed: " + t1);

        // ---- E2: PPA + CodeNet ----
        List<Rec> aug = new ArrayList<>(ppaTrainNew);
        aug.addAll(codeTrain);
        Model m2 = train(aug);
        Metrics t2ppa = evaluate(m2, ppaTestNew);
        Metrics t2code = evaluate(m2, codeTest);
        ObjectNode e2 = MAPPER.createObjectNode();
        e2.set("ppaTest", toJson(t2ppa, m2));
        e2.set("codenetTest", toJson(t2code, m2));
        e2.put("trainSize", aug.size());
        e2.put("trainAi", aug.stream().filter(r -> r.label == 1).count());
        e2.put("trainHuman", aug.stream().filter(r -> r.label == 0).count());
        root.set("E2_augmented", e2);
        System.out.println("E2 PPA+CodeNet (PPA test)   : " + t2ppa);
        System.out.println("E2 PPA+CodeNet (CodeNet test): " + t2code);

        // ---- Giam sat: OOF tren tap train E2 ----
        double[] oof = outOfFold(aug, 5);
        Map<String, List<String>> quarantine = new LinkedHashMap<>();
        quarantine.put("model_disagrees_ai", new ArrayList<>());
        quarantine.put("model_disagrees_human", new ArrayList<>());
        quarantine.put("codenet_looks_ai", new ArrayList<>());
        quarantine.put("no_function_detected", new ArrayList<>());
        quarantine.put("all_zero_features", new ArrayList<>());
        List<Rec> clean = new ArrayList<>();
        for (int i = 0; i < aug.size(); i++) {
            Rec r = aug.get(i);
            double p = oof[i];
            String reason = null;
            boolean zero = r.f.values().stream().allMatch(v -> v == 0.0);
            if (zero) reason = "all_zero_features";
            else if (r.f.getOrDefault("functionCountFeat", 0.0) == 0.0) reason = "no_function_detected";
            else if (!"PPA".equals(r.source) && p >= 0.90) reason = "codenet_looks_ai";
            else if ("PPA".equals(r.source) && r.label == 1 && p < 0.25) reason = "model_disagrees_ai";
            else if ("PPA".equals(r.source) && r.label == 0 && p > 0.80) reason = "model_disagrees_human";
            if (reason == null) clean.add(r);
            else quarantine.get(reason).add(r.id + "," + fmt(p) + "," + r.source + "," + r.group);
        }
        int removed = aug.size() - clean.size();
        root.put("quarantinedCount", removed);
        root.put("oofStrategy", oofStrategy);
        ObjectNode q = MAPPER.createObjectNode();
        int total = 0;
        for (var e : quarantine.entrySet()) {
            ArrayNode arr = MAPPER.createArrayNode();
            for (String s : e.getValue()) arr.add(s);
            q.set(e.getKey(), arr);
            total += e.getValue().size();
        }
        q.put("total", total);
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(new File(out, "quarantine.json"), q);
        System.out.printf("Quarantine: %d/%d mau (PPA %d, CodeNet %d)%n", removed, aug.size(),
                aug.stream().filter(r -> r.source.equals("PPA")).count() - clean.stream().filter(r -> r.source.equals("PPA")).count(),
                aug.stream().filter(r -> r.source.equals("CodeNet")).count() - clean.stream().filter(r -> r.source.equals("CodeNet")).count());

        // ---- E3: train lai sau khi loai mau nghi van ----
        Model m3 = train(clean);
        Metrics t3ppa = evaluate(m3, ppaTestNew);
        Metrics t3code = evaluate(m3, codeTest);
        ObjectNode e3 = MAPPER.createObjectNode();
        e3.set("ppaTest", toJson(t3ppa, m3));
        e3.set("codenetTest", toJson(t3code, m3));
        e3.put("trainSize", clean.size());
        e3.put("quarantined", removed);
        root.set("E3_monitored", e3);
        System.out.println("E3 monitored (PPA test)     : " + t3ppa);
        System.out.println("E3 monitored (CodeNet test) : " + t3code);

        // Luu model bundle (KHONG ghi de ml/model_bundle.weka)
        m3.save(new File(out, "model_bundle_codenet_cpp.weka"), "codenet-cpp-" + System.currentTimeMillis());

        // Xuat du doan chi tiet + OOF de audit
        writePredictions(new File(out, "predictions_e3_ppa_test.csv"), m3, ppaTestNew);
        writePredictions(new File(out, "predictions_e3_codenet_test.csv"), m3, codeTest);
        writeOof(new File(out, "oof_e2_train.csv"), aug, oof);

        MAPPER.writerWithDefaultPrettyPrinter().writeValue(new File(out, "metrics.json"), root);
        System.out.println("Wrote " + new File(out, "metrics.json").getAbsolutePath());
    }

    // =====================================================================
    // DATA
    // =====================================================================

    static List<Rec> load(File f) throws IOException {
        List<Rec> list = new ArrayList<>();
        if (!f.exists()) throw new FileNotFoundException(f.getAbsolutePath());
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                JsonNode n = MAPPER.readTree(line);
                Rec r = new Rec();
                r.id = n.path("id").asText();
                r.source = n.path("source").asText("?");
                r.group = n.path("group").asText("");
                r.split = n.hasNonNull("split") ? n.get("split").asText() : null;
                r.label = n.path("label").asInt(0);
                r.prefilter = n.path("prefilter").asBoolean(false);
                r.shortCode = n.path("short").asBoolean(false);
                JsonNode fj = n.get("features");
                if (fj != null) {
                    var it = fj.fields();
                    while (it.hasNext()) {
                        var e = it.next();
                        r.f.put(e.getKey(), e.getValue().asDouble(0.0));
                    }
                }
                list.add(r);
            }
        }
        return list;
    }

    static List<Rec> filter(List<Rec> in, String split) {
        List<Rec> out = new ArrayList<>();
        for (Rec r : in) if (split.equals(r.split)) out.add(r);
        return out;
    }

    static List<Rec> filterCode(List<Rec> in, String split) {
        return filter(in, split);
    }

    static int stableHash(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(s.getBytes(StandardCharsets.UTF_8));
            int v = ((d[0] & 0xff) << 24) | ((d[1] & 0xff) << 16) | ((d[2] & 0xff) << 8) | (d[3] & 0xff);
            return v == Integer.MIN_VALUE ? 0 : Math.abs(v);
        } catch (Exception e) {
            return Math.abs(Objects.hashCode(s));
        }
    }

    // =====================================================================
    // TRAIN / EVAL (Weka, dung cau hinh WekaClassificationService)
    // =====================================================================

    static class Model {
        RandomForest finalModel, ensembleModel, baselineModel;
        String[] names;
        Instances header;
        String[] candidatesUsed;

        void save(File f, String version) throws Exception {
            SerializationHelper.write(f.getAbsolutePath(), new Object[]{
                    baselineModel, finalModel, ensembleModel, names, header,
                    version, THRESHOLD, UNCERTAIN_LOW, THRESHOLD
            });
        }
    }

    static String[] candidatesFor(List<Rec> recs) {
        List<String> names = new ArrayList<>();
        for (String name : MlFeatureVectorBuilder.MODEL_CANDIDATE_NAMES) {
            if (variance(recs, name) > 0.0) names.add(name);
        }
        return names.toArray(new String[0]);
    }

    static double variance(List<Rec> recs, String name) {
        double sum = 0, sumSq = 0; int n = 0;
        for (Rec r : recs) {
            double v = r.f.getOrDefault(name, 0.0);
            sum += v; sumSq += v * v; n++;
        }
        if (n == 0) return 0;
        double mean = sum / n;
        return Math.max(0.0, sumSq / n - mean * mean);
    }

    static Model train(List<Rec> recs) throws Exception { return train(recs, new String[0]); }

    /** Nhu train(recs) nhung them danh sach feature ngoai (vi du x_*) neu co phuong sai. */
    static Model train(List<Rec> recs, String[] extra) throws Exception {
        Model m = new Model();
        List<String> names = new ArrayList<>(Arrays.asList(candidatesFor(recs)));
        for (String e : extra) if (!names.contains(e) && variance(recs, e) > 0.0) names.add(e);
        m.names = names.toArray(new String[0]);
        m.candidatesUsed = m.names;
        m.header = header(m.names);
        Instances data = toInstances(recs, m.names, m.header);

        m.baselineModel = new RandomForest();
        m.baselineModel.setNumIterations(100);
        m.baselineModel.setSeed(42);
        m.baselineModel.buildClassifier(data);

        m.finalModel = new RandomForest();
        m.finalModel.setNumIterations(500);
        m.finalModel.setSeed(42);
        m.finalModel.buildClassifier(data);

        m.ensembleModel = new RandomForest();
        m.ensembleModel.setNumIterations(250);
        m.ensembleModel.setSeed(7);
        m.ensembleModel.buildClassifier(data);
        return m;
    }

    static Instances header(String[] names) {
        ArrayList<Attribute> attrs = new ArrayList<>();
        for (String n : names) attrs.add(new Attribute(n));
        attrs.add(new Attribute("label", List.of("human", "ai")));
        Instances h = new Instances("ppa-codenet", attrs, 0);
        h.setClassIndex(attrs.size() - 1);
        return h;
    }

    static Instances toInstances(List<Rec> recs, String[] names, Instances header) {
        Instances data = new Instances(header, recs.size());
        for (Rec r : recs) {
            double[] vals = new double[names.length + 1];
            for (int i = 0; i < names.length; i++) {
                double v = r.f.getOrDefault(names[i], 0.0);
                vals[i] = (Double.isNaN(v) || Double.isInfinite(v)) ? 0.0 : v;
            }
            vals[names.length] = r.label;
            DenseInstance inst = new DenseInstance(1.0, vals);
            inst.setDataset(data);
            data.add(inst);
        }
        return data;
    }

    static double probAi(Model m, Rec r) throws Exception {
        double[] vals = new double[m.names.length + 1];
        for (int i = 0; i < m.names.length; i++) {
            double v = r.f.getOrDefault(m.names[i], 0.0);
            vals[i] = (Double.isNaN(v) || Double.isInfinite(v)) ? 0.0 : v;
        }
        vals[m.names.length] = weka.core.Utils.missingValue();
        DenseInstance inst = new DenseInstance(1.0, vals);
        inst.setDataset(m.header);
        double[] a = m.finalModel.distributionForInstance(inst);
        double[] b = m.ensembleModel.distributionForInstance(inst);
        return (a[1] + b[1]) / 2.0;
    }

    static Metrics evaluate(Model m, List<Rec> test) throws Exception {
        Metrics k = new Metrics();
        k.n = test.size();
        double[] probs = new double[test.size()];
        int[] labels = new int[test.size()];
        for (int i = 0; i < test.size(); i++) {
            Rec r = test.get(i);
            labels[i] = r.label;
            probs[i] = probAi(m, r);
            if (r.label == 1) k.pos++; else k.neg++;
            String pred;
            if (probs[i] >= THRESHOLD) pred = "ai";
            else if (probs[i] >= UNCERTAIN_LOW) pred = "uncertain";
            else pred = "human";
            if (pred.equals("uncertain")) { k.uncertain++; continue; }
            if (pred.equals("ai") && r.label == 1) k.tp++;
            else if (pred.equals("ai") && r.label == 0) k.fp++;
            else if (pred.equals("human") && r.label == 0) k.tn++;
            else k.fn++;
        }
        int correct = k.tp + k.tn;
        k.accuracy = (double) correct / Math.max(1, k.tp + k.fp + k.tn + k.fn);
        k.strictAccuracy = (double) correct / Math.max(1, k.n);
        k.coverage = (double) (k.n - k.uncertain) / Math.max(1, k.n);
        k.precisionAi = (k.tp + k.fp) == 0 ? 0 : (double) k.tp / (k.tp + k.fp);
        k.recallAi = k.pos == 0 ? 0 : (double) k.tp / k.pos;
        k.f1Ai = (k.precisionAi + k.recallAi) == 0 ? 0
                : 2 * k.precisionAi * k.recallAi / (k.precisionAi + k.recallAi);
        k.fpr = k.neg == 0 ? 0 : (double) k.fp / k.neg;
        k.recallHuman = k.neg == 0 ? 0 : (double) k.tn / k.neg;
        k.auc = auc(probs, labels);
        return k;
    }

    /**
     * Mann-Whitney AUC voi xu ly hoa diem.
     *
     * <p>Sap xep TANG dan theo xac suat de hang 1 la mau "human" it rui ro nhat;
     * khi do chi so U cua cac mau AI chinh la AUC (dien tich duoi duong ROC).
     * Ban truoc sap xep GIAM dan nen tra ve 1 - AUC.</p>
     */
    static double auc(double[] p, int[] y) {
        List<int[]> idx = new ArrayList<>();
        for (int i = 0; i < p.length; i++) idx.add(new int[]{i});
        Integer[] order = new Integer[p.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Double.compare(p[a], p[b]));
        double[] ranks = new double[p.length];
        int i = 0;
        while (i < order.length) {
            int j = i;
            while (j + 1 < order.length && Double.compare(p[order[j + 1]], p[order[i]]) == 0) j++;
            double rank = (i + j) / 2.0 + 1.0;
            for (int t = i; t <= j; t++) ranks[order[t]] = rank;
            i = j + 1;
        }
        double sumPos = 0; int nPos = 0, nNeg = 0;
        for (int t = 0; t < p.length; t++) {
            if (y[t] == 1) { sumPos += ranks[t]; nPos++; } else nNeg++;
        }
        if (nPos == 0 || nNeg == 0) return Double.NaN;
        return (sumPos - nPos * (nPos + 1) / 2.0) / ((double) nPos * nNeg);
    }

    /**
     * Out-of-fold probabilities.
     *
     * <p>Chia fold theo group (assignment / skeleton) de khong ro ri mau trung
     * lap. Nhung PPA co 4 assignment va NHAN HANG THEO ASSIGNMENT: giu nguyen
     * mot assignment ra khoi tap train se lam mat sach mot lop, moi mau bi cham
     * la "model disagrees" mot cach gia tao. Vi vay sau khi chia theo group,
     * kiem tra tung fold co du 2 lop khong; neu khong thi chia theo id trong
     * tung lop (stratified) va ghi lai chien luoc da dung.</p>
     */
    static String oofStrategy = "group";

    static double[] outOfFold(List<Rec> recs, int k) throws Exception {
        double[] out = new double[recs.size()];
        Map<String, Integer> foldOf = new HashMap<>();
        for (Rec r : recs) foldOf.putIfAbsent(r.id, Math.floorMod(stableHash(r.group), k));
        if (!foldsKeepBothClasses(recs, foldOf, k)) {
            oofStrategy = "stratified-by-label";
            foldOf.clear();
            for (Rec r : recs) {
                long salt = r.label == 1 ? 1_000_003L : 2_000_029L;
                foldOf.put(r.id, (int) Math.floorMod(stableHash(r.group + "#" + r.id) + salt, k));
            }
        }
        for (int fold = 0; fold < k; fold++) {
            List<Rec> trainF = new ArrayList<>(), testF = new ArrayList<>();
            List<Integer> testIdx = new ArrayList<>();
            for (int i = 0; i < recs.size(); i++) {
                Rec r = recs.get(i);
                if (foldOf.get(r.id) == fold) { testF.add(r); testIdx.add(i); }
                else trainF.add(r);
            }
            if (testF.isEmpty() || trainF.isEmpty()) continue;
            boolean has0 = trainF.stream().anyMatch(r -> r.label == 0);
            boolean has1 = trainF.stream().anyMatch(r -> r.label == 1);
            if (!has0 || !has1) { for (int i : testIdx) out[i] = 0.5; continue; }
            Model m = new Model();
            m.names = candidatesFor(trainF);
            m.header = header(m.names);
            Instances data = toInstances(trainF, m.names, m.header);
            m.finalModel = new RandomForest();
            m.finalModel.setNumIterations(300);
            m.finalModel.setSeed(42);
            m.finalModel.buildClassifier(data);
            m.ensembleModel = m.finalModel;
            for (int t = 0; t < testF.size(); t++) out[testIdx.get(t)] = probAi(m, testF.get(t));
        }
        return out;
    }

    /** true neu moi fold deu con du 2 lop trong PHAN TRAIN (khong fold nao rong). */
    static boolean foldsKeepBothClasses(List<Rec> recs, Map<String, Integer> foldOf, int k) {
        for (int fold = 0; fold < k; fold++) {
            boolean anyTest = false, anyTrain = false, trainHas0 = false, trainHas1 = false;
            for (Rec r : recs) {
                if (foldOf.get(r.id) == fold) {
                    anyTest = true;
                } else {
                    anyTrain = true;
                    if (r.label == 0) trainHas0 = true; else trainHas1 = true;
                }
            }
            if (!anyTest) continue;
            if (!anyTrain || !trainHas0 || !trainHas1) return false;
        }
        return true;
    }

    // =====================================================================
    // OUTPUT
    // =====================================================================

    static ObjectNode toJson(Metrics k, Model m) {
        ObjectNode n = MAPPER.createObjectNode();
        n.put("n", k.n); n.put("ai", k.pos); n.put("human", k.neg);
        n.put("accuracy", round(k.accuracy)); n.put("strictAccuracy", round(k.strictAccuracy));
        n.put("coverage", round(k.coverage));
        n.put("precisionAi", round(k.precisionAi)); n.put("recallAi", round(k.recallAi));
        n.put("f1Ai", round(k.f1Ai)); n.put("fpr", round(k.fpr));
        n.put("recallHuman", round(k.recallHuman)); n.put("auc", round(k.auc));
        n.put("tp", k.tp); n.put("fp", k.fp); n.put("tn", k.tn); n.put("fn", k.fn);
        n.put("uncertain", k.uncertain);
        n.put("features", m.names.length);
        return n;
    }

    static void writePredictions(File f, Model m, List<Rec> recs) throws Exception {
        try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(f), StandardCharsets.UTF_8))) {
            w.write("id,source,label,probAi,prediction\n");
            for (Rec r : recs) {
                double p = probAi(m, r);
                String pred = p >= THRESHOLD ? "ai" : (p >= UNCERTAIN_LOW ? "uncertain" : "human");
                w.write(r.id + "," + r.source + "," + r.label + "," + fmt(p) + "," + pred + "\n");
            }
        }
    }

    static void writeOof(File f, List<Rec> recs, double[] oof) throws Exception {
        try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(f), StandardCharsets.UTF_8))) {
            w.write("id,source,group,label,probAi\n");
            for (int i = 0; i < recs.size(); i++) {
                Rec r = recs.get(i);
                w.write(r.id + "," + r.source + "," + r.group + "," + r.label + "," + fmt(oof[i]) + "\n");
            }
        }
    }

    static double round(double v) {
        return Double.isFinite(v) ? Math.round(v * 10000.0) / 10000.0 : -1.0;
    }

    static String fmt(double v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }
}
