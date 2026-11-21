package makko.dev.application.service.detection.basefile;

import makko.dev.domain.entity.CodeSnippet;

public interface BaseFileDetectionService {
    /**
     * Phan tich noi dung code de xac dinh xem day co phai la code mau (Base File) hay khong.
     * @param content Noi dung code da duoc chuan hoa.
     * @param prompt Cau lenh gui AI.
     * @return "BASE" neu la code mau, "STUDENT" neu la bai lam sinh vien.
     */
    String detectBaseFile(String content, String prompt);

    /**
     * Xac dinh snippet co phai Base File hay khong (heuristic + AI).
     */
    boolean isBaseFile(CodeSnippet snippet);
}
