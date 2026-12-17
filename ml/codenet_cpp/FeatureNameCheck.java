import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import weka.core.SerializationHelper;

import java.io.File;
import java.util.Arrays;
import java.util.List;

/** Kiem tra ten feature cua bundle co ton tai trong FULL_FEATURE_NAMES cua he thong. */
public class FeatureNameCheck {
    public static void main(String[] args) throws Exception {
        List<String> full = Arrays.asList(MlFeatureVectorBuilder.FULL_FEATURE_NAMES);
        System.out.println("FULL_FEATURE_NAMES=" + full.size());
        for (String a : args) {
            Object[] arr = (Object[]) SerializationHelper.read(new File(a).getAbsolutePath());
            for (String n : (String[]) arr[3]) {
                if (!full.contains(n)) {
                    System.out.println("  THIEU trong he thong: " + n + " (" + new File(a).getName() + ")");
                }
            }
            System.out.printf("  %s: khop %d/%d%n", new File(a).getName(),
                    ((String[]) arr[3]).length - (int) Arrays.stream((String[]) arr[3]).filter(n -> !full.contains(n)).count(),
                    ((String[]) arr[3]).length);
        }
    }
}
