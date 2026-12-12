package makko.dev.application.service.ml.model;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Resolve mot vi tri model duy nhat cho ca qua trinh train va predict.
 *
 * <p>Van de cu: {@code ppa.ml.model-path} la duong dan tuong doi, nen tuy theo
 * working directory (thu muc goc project hay {@code presentation/}) ma ung dung
 * co the nap hai bo model khac nhau. Dieu nay khien ket qua danh gia va du doan
 * khong nhat quan.</p>
 *
 * <p>Quy tac moi:</p>
 * <ol>
 *   <li>Duong dan tuyet doi duoc giu nguyen.</li>
 *   <li>Duong dan tuong doi duoc neo vao thu muc goc project (thu muc chua
 *       {@code settings.gradle} hoac {@code settings.gradle.kts}).</li>
 *   <li>Neu khong tim thay dau hieu project root, dung working directory hien
 *       tai nhu cu.</li>
 * </ol>
 *
 * <p>Nho vay ca train lan predict deu doc/ghi cung mot file, bat ke ung dung
 * duoc khoi dong tu module nao.</p>
 */
public final class ModelPathResolver {

    private static final Logger log = LoggerFactory.getLogger(ModelPathResolver.class);

    private ModelPathResolver() {
    }

    /**
     * Tra ve file model da duoc neo vao project root (neu la duong dan tuong doi).
     *
     * @param configuredPath duong dan lay tu cau hinh (co the null/blank)
     * @param fallbackPath   duong dan mac dinh neu cau hinh trong
     */
    public static File resolve(String configuredPath, String fallbackPath) {
        String raw = (configuredPath == null || configuredPath.isBlank())
                ? fallbackPath : configuredPath;
        File direct = new File(raw);
        if (direct.isAbsolute()) {
            return direct.getAbsoluteFile();
        }
        Path root = findProjectRoot();
        File resolved = root.resolve(raw).normalize().toFile().getAbsoluteFile();
        if (!resolved.equals(direct.getAbsoluteFile())) {
            log.debug("Model path '{}' resolved against project root '{}' -> {}",
                    raw, root, resolved);
        }
        return resolved;
    }

    /**
     * Tim thu muc goc project bang cach di nguoc tu working directory len tren.
     * Dau hieu: {@code settings.gradle} hoac {@code settings.gradle.kts}.
     */
    public static Path findProjectRoot() {
        Path current = Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        for (Path p = current; p != null; p = p.getParent()) {
            if (Files.isRegularFile(p.resolve("settings.gradle"))
                    || Files.isRegularFile(p.resolve("settings.gradle.kts"))) {
                return p;
            }
        }
        return current;
    }

    /**
     * SHA-256 cua file model, dung de ghi log/metadata va phat hien model bi
     * thay the ngoai y muon.
     */
    public static String sha256(File file) {
        if (file == null || !file.isFile()) {
            return null;
        }
        try (InputStream in = Files.newInputStream(file.toPath())) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            StringBuilder sb = new StringBuilder(digest.getDigestLength() * 2);
            for (byte b : digest.digest()) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (IOException | NoSuchAlgorithmException e) {
            log.debug("Could not compute SHA-256 for {}: {}", file, e.getMessage());
            return null;
        }
    }
}
