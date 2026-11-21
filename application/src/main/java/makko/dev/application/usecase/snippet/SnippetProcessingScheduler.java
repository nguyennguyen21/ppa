package makko.dev.application.usecase.snippet;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Bo lap lich cho pipeline xu ly snippet.
 *
 * <p>Chi quan ly @Scheduled va kich hoat orchestrator dinh ky. Trach nhiem dieu
 * phoi batch va xu ly tung snippet nam o {@link SnippetProcessingOrchestrator}.</p>
 */
@Service
public class SnippetProcessingScheduler {

    private final SnippetProcessingOrchestrator orchestrator;

    public SnippetProcessingScheduler(SnippetProcessingOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @Scheduled(fixedDelayString = "${ppa.pipeline.scheduler-delay-ms:500}")
    public void run() {
        orchestrator.processPendingSnippets();
    }
}
