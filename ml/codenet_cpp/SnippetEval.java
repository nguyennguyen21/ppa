import java.io.*;
import java.util.*;

/**
 * Do xem o muc "snippet" (chi ham, khong main/include) co tach duoc
 * AI viet doan ngan khoi nguoi viet doan ngan khong.
 *
 * Bo du lieu: snippet/snip_*.jsonl (da FeatureDump -> snippet/feat_*.jsonl).
 *  - human: LeetCode (bo vo class Solution), SV, PPA (bo main)
 *  - AI   : ham lay tu file day du cua chatgpt/claude/gemini/qwen, va AI that HF
 *  - test that: 195 manh Gemini viet truc tiep duoi dang ham
 */
public class SnippetEval {

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : ".";
        boolean plus = args.length > 1 && "plus".equals(args[1]);
        String[] extra = plus ? extraNames() : new String[0];
        File sn = new File(dir, "snippet");

        List<TrainMonitor.Rec> lc = TrainMonitor.load(new File(sn, "feat_snip_lc.jsonl"));
        List<TrainMonitor.Rec> sv = TrainMonitor.load(new File(sn, "feat_snip_sv.jsonl"));
        List<TrainMonitor.Rec> ppa = TrainMonitor.load(new File(sn, "feat_snip_ppa.jsonl"));
        List<TrainMonitor.Rec> ai = TrainMonitor.load(new File(sn, "feat_snip_ai.jsonl"));
        List<TrainMonitor.Rec> hf = TrainMonitor.load(new File(sn, "feat_snip_hf.jsonl"));
        List<TrainMonitor.Rec> frag = TrainMonitor.load(new File(sn, "feat_snip_frag.jsonl"));
        List<TrainMonitor.Rec> cn = TrainMonitor.load(new File(sn, "feat_snip_cn.jsonl"));

        List<TrainMonitor.Rec> lcTr = TrainMonitor.filter(lc, "train"), lcTe = TrainMonitor.filter(lc, "test");
        List<TrainMonitor.Rec> svTr = TrainMonitor.filter(sv, "train"), svTe = TrainMonitor.filter(sv, "test");
        List<TrainMonitor.Rec> ppaTr = TrainMonitor.filter(ppa, "train"), ppaTe = TrainMonitor.filter(ppa, "test");
        List<TrainMonitor.Rec> aiTr = TrainMonitor.filter(ai, "train"), aiTe = TrainMonitor.filter(ai, "test");
        List<TrainMonitor.Rec> hfTr = TrainMonitor.filter(hf, "train"), hfTe = TrainMonitor.filter(hf, "test");
        List<TrainMonitor.Rec> frTr = TrainMonitor.filter(frag, "train"), frTe = TrainMonitor.filter(frag, "test");
        List<TrainMonitor.Rec> cnTr = TrainMonitor.filter(cn, "train"), cnTe = TrainMonitor.filter(cn, "test");

        List<TrainMonitor.Rec> humanAll = cat(lcTr, svTr, ppaTr);
        List<TrainMonitor.Rec> aiGptClaude = byGen(aiTr, "chatgpt", "claude");
        List<TrainMonitor.Rec> aiAllNoFrag = byGen(aiTr, "chatgpt", "claude", "qwen");

        Map<String, List<TrainMonitor.Rec>> exps = new LinkedHashMap<>();
        // N1: chi hoc LeetCode human -> AI course. De do "hoc theo mien bai" bao nhieu.
        exps.put("N1_lcHuman_vs_courseAI", cat(lcTr, aiGptClaude));
        // N2: human da dang (LC+SV+PPA) + AI that + AI course
        exps.put("N2_humanAll+aiAll", cat(cat(humanAll, hfTr), aiAllNoFrag));
        // N3: N2 + 195 manh Gemini trong train = tran tren (in-domain)
        exps.put("N3_N2+fragTrain", cat(cat(cat(humanAll, hfTr), aiAllNoFrag), frTr));
        // N4: N2 + 299 snippet CodeNet (human ngan that, co ham, khong main)
        exps.put("N4_N2+codenetShort", cat(cat(cat(cat(humanAll, cnTr), hfTr), aiAllNoFrag), new ArrayList<>()));
        // N5: human cung mien bai (SV+PPA+CodeNet ngan), bo LeetCode dai dien
        exps.put("N5_domainHuman", cat(cat(cat(svTr, ppaTr), cnTr), aiGptClaude));
        // N6: chi CodeNet ngan lam human, AI course -> do "van phong AI" thuan
        exps.put("N6_codenetOnly", cat(cnTr, aiGptClaude));

        for (var e : exps.entrySet()) {
            TrainMonitor.Model m = TrainMonitor.train(e.getValue(), extra);
            int pos = 0;
            for (TrainMonitor.Rec r : e.getValue()) pos += r.label;
            System.out.printf("%n== %s train=%d ai=%d features=%d%n",
                    e.getKey(), e.getValue().size(), pos, m.names.length);
            row("lcTest(human)", m, lcTe);
            row("svTest(human)", m, svTe);
            row("ppaTest(human)", m, ppaTe);
            row("aiTest(course)", m, aiTe);
            row("hfTest(AI that)", m, hfTe);
            row("frag(200 AI moi)", m, frag);
            row("qwen(held gen)", m, byGen(aiTe, "qwen"));
            row("codenetShort", m, cnTe);
            if (e.getKey().startsWith("N4_") || e.getKey().startsWith("N5_")) {
                sweep(e.getKey(), m, frag, lcTe, aiTe, hfTe, cnTe);
            }
            if (e.getKey().startsWith("N4_")) {
                m.save(new File(sn, "model_bundle_snippet.weka"), "snippet-n4-" + System.currentTimeMillis());
                System.out.println("   saved snippet/model_bundle_snippet.weka (N4)");
            }
        }

        // --- Kiem tra mien bai: 2 bo human khac nhau cho cung 1 bo AI
        System.out.printf("%n== Kiem tra cheo mien bai (tach rieng, khong tron)%n");
        TrainMonitor.Model onlyLc = TrainMonitor.train(cat(lcTr, aiGptClaude), extra);
        row("  lcTrained -> ppa", onlyLc, ppaTe);
        row("  lcTrained -> sv", onlyLc, svTe);
        row("  lcTrained -> frag", onlyLc, frag);
        TrainMonitor.Model onlyPpa = TrainMonitor.train(cat(cat(ppaTr, svTr), aiGptClaude), extra);
        row("  ppaTrained -> lc", onlyPpa, lcTe);
        row("  ppaTrained -> frag", onlyPpa, frag);

        System.out.printf("%n== Co mau%n");
        System.out.printf("  lc train/test = %d/%d, sv=%d/%d, ppa=%d/%d, ai=%d/%d, hf=%d/%d, frag=%d/%d, cn=%d/%d%n",
                lcTr.size(), lcTe.size(), svTr.size(), svTe.size(), ppaTr.size(), ppaTe.size(),
                aiTr.size(), aiTe.size(), hfTr.size(), hfTe.size(), frTr.size(), frTe.size(),
                cnTr.size(), cnTe.size());
    }

    static String[] extraNames() {
        return new String[]{
                "x_divider", "x_stepComment", "x_vietComment", "x_commentWords", "x_stdPrefix",
                "x_bitsInclude", "x_usingNs", "x_rangeFor", "x_autoKw", "x_endl", "x_cout",
                "x_printf", "x_spacedAssign", "x_tabIndent", "x_indent4", "x_indent2",
                "x_trailingWs", "x_longestLine"};
    }

    @SafeVarargs
    static List<TrainMonitor.Rec> cat(List<TrainMonitor.Rec>... parts) {
        List<TrainMonitor.Rec> o = new ArrayList<>();
        for (List<TrainMonitor.Rec> p : parts) o.addAll(p);
        return o;
    }

    static List<TrainMonitor.Rec> byGen(List<TrainMonitor.Rec> in, String... gens) {
        List<TrainMonitor.Rec> out = new ArrayList<>();
        for (TrainMonitor.Rec r : in)
            for (String g : gens) if (r.source.equals("SNIP_AI:" + g)) { out.add(r); break; }
        return out;
    }

    /** Doi ngung: recall tren AI that (frag) vs FPR tren human that (LeetCode). */
    static void sweep(String name, TrainMonitor.Model m, List<TrainMonitor.Rec> pos,
                      List<TrainMonitor.Rec> neg, List<TrainMonitor.Rec> courseAI,
                      List<TrainMonitor.Rec> hfAI, List<TrainMonitor.Rec> cnHuman) throws Exception {
        double[] p = new double[pos.size() + neg.size()];
        int[] y = new int[p.length];
        for (int i = 0; i < pos.size(); i++) { p[i] = TrainMonitor.probAi(m, pos.get(i)); y[i] = 1; }
        for (int i = 0; i < neg.size(); i++) {
            p[pos.size() + i] = TrainMonitor.probAi(m, neg.get(i));
            y[pos.size() + i] = 0;
        }
        double[] cq = new double[courseAI.size()];
        for (int i = 0; i < cq.length; i++) cq[i] = TrainMonitor.probAi(m, courseAI.get(i));
        double[] hq = new double[hfAI.size()];
        for (int i = 0; i < hq.length; i++) hq[i] = TrainMonitor.probAi(m, hfAI.get(i));
        double[] nq = new double[cnHuman.size()];
        for (int i = 0; i < nq.length; i++) nq[i] = TrainMonitor.probAi(m, cnHuman.get(i));

        System.out.printf("\n   -- %s: duong doi ngung (frag vs lcTest) AUC=%.3f%n", name, TrainMonitor.auc(p, y));
        for (double t = 0.10; t < 0.65; t += 0.05) {
            int tp = 0, fp = 0, c = 0, h = 0, n = 0;
            for (int i = 0; i < p.length; i++) if (p[i] >= t) { if (y[i] == 1) tp++; else fp++; }
            for (double v : cq) if (v >= t) c++;
            for (double v : hq) if (v >= t) h++;
            for (double v : nq) if (v >= t) n++;
            System.out.printf("      thr=%.2f  fragR=%.3f  lcFPR=%.3f  courseAI_R=%.3f  hfAI_R=%.3f  codenetShortFPR=%.3f%n",
                    t, (double) tp / pos.size(), (double) fp / neg.size(),
                    (double) c / cq.length, (double) h / hq.length, (double) n / nq.length);
        }
    }

    static void row(String name, TrainMonitor.Model m, List<TrainMonitor.Rec> recs) throws Exception {
        if (recs.isEmpty()) { System.out.printf("   %-16s (rong)%n", name); return; }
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
        System.out.printf("   %-16s n=%4d(ai=%3d) R=%.3f FPR=%.3f AUC=%s%n",
                name, p.length, ai, rec, fpr, Double.isFinite(auc) ? String.format("%.3f", auc) : "-");
    }
}
