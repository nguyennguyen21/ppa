package makko.dev.application.service.ml.model;
import makko.dev.application.service.ml.model.WekaClusteringService;

import weka.clusterers.SimpleKMeans;
import weka.core.DenseInstance;
import weka.core.Instance;
import weka.core.Instances;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class WekaClusteringService {

    private static final Logger log = LoggerFactory.getLogger(WekaClusteringService.class);

    public static class ClusterResult {
        public final int[] labels;       // cluster id per sample (-1 = noise for DBSCAN)
        public final int numClusters;
        public final int numNoise;
        public ClusterResult(int[] labels, int numClusters, int numNoise) {
            this.labels = labels; this.numClusters = numClusters; this.numNoise = numNoise;
        }
    }

    /** K-Means: chon K bang Silhouette (euclidean). */
    public ClusterResult kmeans(double[][] data, int maxK) throws Exception {
        if (data == null || data.length == 0) {
            return new ClusterResult(new int[0], 0, 0);
        }
        Instances insts = toInstances(data);
        int bestK = 2, bestScore = -2; // silhouette in [-1,1]
        // try K
        int limit = Math.min(maxK, data.length - 1);
        if (limit < 2) limit = 2;
        for (int k = 2; k <= limit; k++) {
            SimpleKMeans km = new SimpleKMeans();
            km.setNumClusters(k);
            km.setSeed(42);
            km.buildClusterer(insts);
            int[] labels = assignKMeans(km, insts);
            double sil = silhouette(data, labels);
            log.debug("KMeans K={} silhouette={}", k, sil);
            if (sil > bestScore) { bestScore = (int)Math.round(sil*1000); bestK = k; }
        }
        // retrain best
        SimpleKMeans km = new SimpleKMeans();
        km.setNumClusters(bestK);
        km.setSeed(42);
        km.buildClusterer(insts);
        int[] labels = assignKMeans(km, insts);
        int nClusters = new HashSet<>(Arrays.stream(labels).boxed().toList()).size();
        // remove -1 not in kmeans
        log.info("KMeans best K={} (silhouette~{}) clusters={}", bestK, bestScore/1000.0, nClusters);
        return new ClusterResult(labels, nClusters, 0);
    }

    /** DBSCAN: phat hien nhom dao van + noise (tu implement). */
    public ClusterResult dbscan(double[][] data, double eps, int minPts) throws Exception {
        if (data == null || data.length == 0) {
            return new ClusterResult(new int[0], 0, 0);
        }
        int n = data.length;
        int[] labels = new int[n];
        Arrays.fill(labels, -2); // -2 = unvisited
        int clusterId = 0;
        for (int i = 0; i < n; i++) {
            if (labels[i] != -2) continue;
            List<Integer> neighbors = rangeQuery(data, i, eps);
            if (neighbors.size() < minPts) {
                labels[i] = -1; // noise
                continue;
            }
            labels[i] = clusterId;
            List<Integer> seeds = new ArrayList<>(neighbors);
            int si = 0;
            while (si < seeds.size()) {
                int q = seeds.get(si++);
                if (labels[q] == -1) labels[q] = clusterId;
                if (labels[q] != -2) continue;
                labels[q] = clusterId;
                List<Integer> nq = rangeQuery(data, q, eps);
                if (nq.size() >= minPts) {
                    for (int nb : nq) {
                        if (labels[nb] == -2 || labels[nb] == -1) {
                            if (!seeds.contains(nb)) seeds.add(nb);
                        }
                    }
                }
            }
            clusterId++;
        }
        // convert -2 (shouldn't remain) to -1
        for (int i = 0; i < n; i++) if (labels[i] == -2) labels[i] = -1;

        Set<Integer> clusters = new HashSet<>();
        int noise = 0;
        for (int l : labels) {
            if (l == -1) noise++;
            else clusters.add(l);
        }
        log.info("DBSCAN: {} clusters, {} noise", clusters.size(), noise);
        return new ClusterResult(labels, clusters.size(), noise);
    }

    private List<Integer> rangeQuery(double[][] data, int idx, double eps) {
        List<Integer> res = new ArrayList<>();
        for (int i = 0; i < data.length; i++) {
            if (euclid(data[idx], data[i]) <= eps) res.add(i);
        }
        return res;
    }

    private Instances toInstances(double[][] data) {
        int nAttr = data[0].length;
        ArrayList<weka.core.Attribute> attrs = new ArrayList<>();
        for (int i = 0; i < nAttr; i++) attrs.add(new weka.core.Attribute("f" + i));
        Instances insts = new Instances("data", attrs, data.length);
        for (double[] row : data) {
            DenseInstance inst = new DenseInstance(nAttr);
            inst.setDataset(insts);
            for (int i = 0; i < nAttr; i++) {
                double v = row[i];
                if (Double.isNaN(v) || Double.isInfinite(v)) v = 0.0;
                inst.setValue(i, v);
            }
            insts.add(inst);
        }
        return insts;
    }

    private int[] assignKMeans(SimpleKMeans km, Instances insts) throws Exception {
        int[] labels = new int[insts.numInstances()];
        for (int i = 0; i < insts.numInstances(); i++) {
            labels[i] = km.clusterInstance(insts.instance(i));
        }
        return labels;
    }

    /** Silhouette score (euclidean) don gian. */
    private double silhouette(double[][] data, int[] labels) {
        int n = data.length;
        Set<Integer> clusters = new HashSet<>();
        for (int l : labels) if (l >= 0) clusters.add(l);
        if (clusters.size() < 2) return -1.0;
        double total = 0.0;
        for (int i = 0; i < n; i++) {
            // a(i): avg distance to same cluster
            List<Integer> same = new ArrayList<>();
            for (int j = 0; j < n; j++) if (i != j && labels[j] == labels[i]) same.add(j);
            double a = 0.0;
            if (!same.isEmpty()) {
                for (int j : same) a += euclid(data[i], data[j]);
                a /= same.size();
            }
            // b(i): min avg distance to other cluster
            double b = Double.MAX_VALUE;
            for (int c : clusters) {
                if (c == labels[i]) continue;
                List<Integer> other = new ArrayList<>();
                for (int j = 0; j < n; j++) if (labels[j] == c) other.add(j);
                if (other.isEmpty()) continue;
                double avg = 0.0;
                for (int j : other) avg += euclid(data[i], data[j]);
                avg /= other.size();
                b = Math.min(b, avg);
            }
            if (b == Double.MAX_VALUE) b = 0.0;
            double denom = Math.max(a, b);
            double s = (denom == 0) ? 0.0 : (b - a) / denom;
            total += s;
        }
        return total / n;
    }

    private double euclid(double[] a, double[] b) {
        double s = 0.0;
        int len = Math.min(a.length, b.length);
        for (int i = 0; i < len; i++) {
            double d = a[i] - b[i];
            s += d * d;
        }
        return Math.sqrt(s);
    }
}
