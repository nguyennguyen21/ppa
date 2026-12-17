import weka.core.SerializationHelper;

import java.io.File;

/** In thong tin bundle: version, feature names, threshold. */
public class BundleInfo {
    public static void main(String[] args) throws Exception {
        for (String a : args) {
            File f = new File(a);
            Object[] arr = (Object[]) SerializationHelper.read(f.getAbsolutePath());
            System.out.printf("%s%n  size=%.2fMB  elements=%d%n", f.getName(), f.length() / 1048576.0, arr.length);
            for (int i = 0; i < arr.length; i++) {
                Object o = arr[i];
                String t = o == null ? "null" : o.getClass().getSimpleName();
                String v = (o instanceof String || o instanceof Number) ? String.valueOf(o) : "";
                System.out.printf("  [%d] %s %s%n", i, t, v);
            }
            String[] names = (String[]) arr[3];
            System.out.println("  features=" + names.length);
            System.out.println("  " + String.join(",", names));
        }
    }
}
