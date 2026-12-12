package makko.dev.application.service.ml.scheduler;
import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.service.ml.scheduler.MlRetrainScheduler;

import makko.dev.application.usecase.ml.RunMlPipelineUseCase;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Retrain dinh ky model human/AI.
 *
 * <p>Chi chay khi:</p>
 * <ul>
 *   <li>{@code ppa.ml.retrain-enabled=true};</li>
 *   <li>so snippet da co nhan (human/ai) &gt;= {@code ppa.ml.retrain-min-labeled};</li>
 *   <li>khong co lan retrain nao khac dang chay (tranh 2 pipeline cung ghi
 *       model file va bang classification).</li>
 * </ul>
 *
 * <p>Lich mac dinh: 02:00 Chu nhat. Model cu duoc service Weka backup truoc khi
 * ghi de (xem {@code WekaClassificationService.save}).</p>
 */
@Service
public class MlRetrainScheduler {

    private static final Logger log = LoggerFactory.getLogger(MlRetrainScheduler.class);

    private final RunMlPipelineUseCase runMlPipelineUseCase;
    private final CodeSnippetRepository snippetRepo;
    private final WekaClassificationService classificationService;
    private final boolean enabled;
    private final long minLabeled;
    private final double testRatio;
    private final double minF1;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public MlRetrainScheduler(RunMlPipelineUseCase runMlPipelineUseCase,
                              CodeSnippetRepository snippetRepo,
                              WekaClassificationService classificationService,
                              @Value("${ppa.ml.retrain-enabled:true}") boolean enabled,
                              @Value("${ppa.ml.retrain-min-labeled:200}") long minLabeled,
                              @Value("${ppa.ml.retrain-test-ratio:0.2}") double testRatio,
                              @Value("${ppa.ml.retrain-min-f1:0.0}") double minF1) {
        this.runMlPipelineUseCase = runMlPipelineUseCase;
        this.snippetRepo = snippetRepo;
        this.classificationService = classificationService;
        this.enabled = enabled;
        this.minLabeled = Math.max(20, minLabeled);
        this.testRatio = Math.max(0.05, Math.min(0.5, testRatio));
        this.minF1 = Double.isFinite(minF1) ? Math.max(0.0, Math.min(1.0, minF1)) : 0.0;
    }

    @Scheduled(cron = "${ppa.ml.retrain-cron:0 0 2 * * SUN}")
    public void scheduledRetrain() {
        if (!enabled) {
            log.debug("Scheduled ML retrain disabled (ppa.ml.retrain-enabled=false).");
            return;
        }
        if (!running.compareAndSet(false, true)) {
            log.warn("Scheduled ML retrain skipped: another retrain is already running.");
            return;
        }
        try {
            long labeled;
            try {
                labeled = snippetRepo.countLabeled();
            } catch (Exception e) {
                log.warn("Scheduled ML retrain skipped: could not count labeled snippets: {}",
                        e.getMessage());
                return;
            }
            if (labeled < minLabeled) {
                log.info("Scheduled ML retrain skipped: only {} labeled snippets (need {}).",
                        labeled, minLabeled);
                return;
            }
            log.info("Starting scheduled ML retrain (labeled={}, testRatio={})...",
                    labeled, testRatio);
            CompletableFuture<RunMlPipelineUseCase.Result> future =
                    runMlPipelineUseCase.run(testRatio);
            RunMlPipelineUseCase.Result result = future.get();
            log.info("Scheduled ML retrain finished: modelVersion={}, testF1={}, upserted={}.",
                    result == null ? "null" : result.modelVersion,
                    result == null ? null : result.testF1Macro,
                    result == null ? 0 : result.classificationRowsUpserted);
            enforceQualityGate(result, "scheduled");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Scheduled ML retrain interrupted: {}", e.getMessage());
        } catch (Exception e) {
            log.error("Scheduled ML retrain failed: {}", e.getMessage(), e);
        } finally {
            running.set(false);
        }
    }

    /**
     * Chat luong toi thieu: neu F1 tren tap test thap hon nguong, khoi phuc
     * bundle model truoc do thay vi dua model kem vao san xuat.
     */
    private void enforceQualityGate(RunMlPipelineUseCase.Result result, String trigger) {
        if (result == null || minF1 <= 0.0) {
            return;
        }
        double f1 = result.testF1Macro;
        if (!Double.isFinite(f1)) {
            log.warn("ML retrain ({}): khong co test F1 hop le, bo qua quality gate.", trigger);
            return;
        }
        if (f1 + 1e-9 >= minF1) {
            log.info("ML retrain ({}): test F1={} dat nguong {}; giu model moi.",
                    trigger, f1, minF1);
            return;
        }
        log.error("ML retrain ({}): test F1={} duoi nguong {}; khoi phuc model truoc do.",
                trigger, f1, minF1);
        boolean restored = classificationService != null && classificationService.restoreLatestBackup();
        if (!restored) {
            log.error("ML retrain ({}): KHONG khoi phuc duoc model cu. Can can thiep thu cong!", trigger);
        }
    }

    /** Cho phep trigger thu cong (test/ops) voi cung cac guard. */
    public boolean triggerNow() {
        if (!running.compareAndSet(false, true)) {
            return false;
        }
        try {
            long labeled = snippetRepo.countLabeled();
            if (labeled < minLabeled) {
                log.info("Manual ML retrain rejected: only {} labeled snippets (need {}).",
                        labeled, minLabeled);
                // Phai nha co de cac lan retrain sau (thu cong hoac scheduler)
                // khong bi chan vinh vien boi mot lan tu choi.
                running.set(false);
                return false;
            }
            runMlPipelineUseCase.run(testRatio)
                    .whenComplete((r, ex) -> {
                        if (ex != null) {
                            log.error("Manual ML retrain failed: {}", ex.getMessage(), ex);
                        } else {
                            log.info("Manual ML retrain finished: modelVersion={}",
                                    r == null ? "null" : r.modelVersion);
                            enforceQualityGate(r, "manual");
                        }
                        running.set(false);
                    });
            return true;
        } catch (Exception e) {
            running.set(false);
            log.error("Manual ML retrain failed to start: {}", e.getMessage(), e);
            return false;
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public long getMinLabeled() {
        return minLabeled;
    }
}
