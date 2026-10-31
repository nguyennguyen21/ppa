package makko.dev.application.dto;

import java.util.List;

public class PlagiarismHighlightDTO {
    private Integer snippetId;
    private String studentName;
    private String fileName;
    private String rawContent; // Code gốc để frontend hiển thị
    private List<HighlightRange> highlights; // Danh sách các dòng cần tô màu

    // Getters and Setters
    public Integer getSnippetId() { return snippetId; }
    public void setSnippetId(Integer snippetId) { this.snippetId = snippetId; }
    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getRawContent() { return rawContent; }
    public void setRawContent(String rawContent) { this.rawContent = rawContent; }
    public List<HighlightRange> getHighlights() { return highlights; }
    public void setHighlights(List<HighlightRange> highlights) { this.highlights = highlights; }

    public static class HighlightRange {
        private Integer startLine;
        private Integer endLine;
        private String matchType; // Ví dụ: "STSC"

        public HighlightRange(Integer startLine, Integer endLine, String matchType) {
            this.startLine = startLine;
            this.endLine = endLine;
            this.matchType = matchType;
        }
        // Getters
        public Integer getStartLine() { return startLine; }
        public Integer getEndLine() { return endLine; }
        public String getMatchType() { return matchType; }
    }
}