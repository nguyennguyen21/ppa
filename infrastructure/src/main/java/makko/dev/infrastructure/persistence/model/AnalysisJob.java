package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.domain.enums.AnalysisJobType;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Bang rieng cho hang doi phan tich bat dong bo o muc assignment.
 *
 * <p>Khong tai su dung bang {@code processing_queue} vi bang do yeu cau
 * {@code codesnippets_id NOT NULL} (chi phu hop job tung snippet). Bang nay
 * khong co quan he bat buoc voi snippet nen co the chua job cho ca assignment,
 * ke ca khi assignment chua co snippet nao.</p>
 */
@Entity
@Table(name = "analysis_jobs", indexes = {
        @Index(name = "idx_analysis_job_status", columnList = "status, created_at"),
        @Index(name = "idx_analysis_job_assignment", columnList = "assignment_id"),
        @Index(name = "idx_analysis_job_created", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisJob {

    @Id
    @Column(name = "job_id", length = 36, nullable = false, updatable = false)
    private String jobId;

    @Column(name = "assignment_id", length = 100, nullable = false)
    private String assignmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", length = 30, nullable = false)
    private AnalysisJobType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private AnalysisJobStatus status;

    @Column(name = "attempts")
    private Integer attempts;

    @Column(name = "threshold_value")
    private Double threshold;

    @Column(name = "result_json", columnDefinition = "LONGTEXT")
    private String resultJson;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
