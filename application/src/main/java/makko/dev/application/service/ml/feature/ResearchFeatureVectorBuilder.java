package makko.dev.application.service.ml.feature;

import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
import makko.dev.domain.entity.CodeFeatureMetrics;

/**
 * Vector CHO MODEL THU NGHIEM (research only), KHONG phai model san pham.
 *
 * <p>Cau truc 99 chieu = 78 feature goc (model hien tai) + 15 AST + 6 deep signal.
 * Khong viet vao {@code MlFeatureVectorBuilder.FEATURE_NAMES}; khong doi model/DB.
 * So sanh voi baseline 54 feature phai duoc thuc hien tren tap du lieu rieng.</p>
 *
 * <p>Gia tri AST duoc truyen vao tu ngoai (can code + AstParserService). Neu null,
 * 15 chieu mang 0.0 - su dung cho smoke test, khong dung de ket luan hieu qua.</p>
 */
public final class ResearchFeatureVectorBuilder {

    public static final String[] BASE_FEATURE_NAMES = MlFeatureVectorBuilder.FEATURE_NAMES;              // 78
    public static final String[] AST_FEATURE_NAMES = MlFeatureVectorBuilder.AST_FEATURE_NAMES;          // 15
    public static final String[] DEEP_FEATURE_NAMES = DeepSignalFeatureExtractor.FEATURE_NAMES;         // 6

    public static final String[] FEATURE_NAMES = concat(concat(BASE_FEATURE_NAMES, AST_FEATURE_NAMES),
            DEEP_FEATURE_NAMES);                                                                         // 99

    private ResearchFeatureVectorBuilder() {}

    /** Tao vector 99 chieu; astFeatures va code co the null (chi de smoke test). */
    public static double[] build(CodeFeatureMetrics m, FeatureEngineeringService fe,
                                 double[] astFeatures, String code) {
        double[] base = MlFeatureVectorBuilder.toVector(m, fe);
        double[] ast = astFeatures != null ? astFeatures : new double[AST_FEATURE_NAMES.length];
        double[] deep = DeepSignalFeatureExtractor.extract(code).toArray();

        double[] out = new double[FEATURE_NAMES.length];
        System.arraycopy(base, 0, out, 0, base.length);
        for (int i = 0; i < ast.length && i < AST_FEATURE_NAMES.length; i++) {
            out[BASE_FEATURE_NAMES.length + i] = finite(ast[i]);
        }
        for (int i = 0; i < deep.length && i < DEEP_FEATURE_NAMES.length; i++) {
            out[BASE_FEATURE_NAMES.length + AST_FEATURE_NAMES.length + i] = finite(deep[i]);
        }
        return out;
    }

    private static double finite(double v) {
        return Double.isNaN(v) || Double.isInfinite(v) ? 0.0 : v;
    }

    private static String[] concat(String[] a, String[] b) {
        String[] out = new String[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }
}
