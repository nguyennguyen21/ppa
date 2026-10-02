package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "code_snippets_archive")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeSnippetArchive {

    @Id
    @Column(name = "code_id")
    private Integer codeId;

    @Column(name = "language", length = 50)
    private String language;

    @Column(name = "student_name", length = 200)
    private String studentName;

    @Column(name = "file_name", length = 500)
    private String fileName;

    @Column(name = "assignment_id", length = 100)
    private String assignmentId;

    @Column(name = "status", length = 20)
    private String status;

    @Column(name = "archived_at")
    private LocalDateTime archivedAt;

    @Column(name = "original_created_at")
    private LocalDateTime originalCreatedAt;
}