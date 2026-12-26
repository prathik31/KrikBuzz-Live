package com.krikbuzz.commentary;

import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class CommentaryWorker {
    private final CommentaryService service;

    public CommentaryWorker(CommentaryService service) {
        this.service = service;
    }

    @Async("commentaryExecutor")
    public void processAsync(Long jobId) {
        service.process(jobId);
    }

    @Scheduled(fixedDelayString = "${ai.commentary.reconcile-ms:10000}")
    public void recoverPending() {
        service.recoverMissingJobs().forEach(this::processAsync);
        service.pendingJobs().forEach(this::processAsync);
    }
}
