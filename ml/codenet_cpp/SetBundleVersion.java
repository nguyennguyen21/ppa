import weka.core.SerializationHelper;

import java.io.File;

/**
 * Doi chuoi version ben trong bundle .weka.
 *
 * Ly do: cot code_origin_classification.model_version la varchar(20); ten
 * version "course-k3-1797222588775" (24 ky tu) lam moi INSERT bi MySQL cat
 * (ErrorCode 1406) -> classification khong duoc luu.
 *
 * Dung: java SetBundleVersion <bundle.weka> <version moi>
 */
public class SetBundleVersion {
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("usage: SetBundleVersion <bundle.weka> <version>");
            return;
        }
        if (args[1].length() > 20) {
            throw new IllegalArgumentException("version phai <= 20 ky tu: " + args[1]);
        }
        File f = new File(args[0]);
        Object[] arr = (Object[]) SerializationHelper.read(f.getAbsolutePath());
        System.out.println("truoc: " + arr[5] + " (" + String.valueOf(arr[5]).length() + " ky tu)");
        arr[5] = args[1];
        SerializationHelper.write(f.getAbsolutePath(), arr);
        Object[] check = (Object[]) SerializationHelper.read(f.getAbsolutePath());
        System.out.println("sau:   " + check[5] + " (" + String.valueOf(check[5]).length() + " ky tu)");
    }
}
