package com.krikbuzz.commentary;

import com.krikbuzz.match.dto.MatchDeliveryEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class CommentaryEventListener {
    private final CommentaryService service;
    private final CommentaryWorker worker;

    public CommentaryEventListener(CommentaryService service, CommentaryWorker worker) {
        this.service = service;
        this.worker = worker;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("commentaryExecutor")
    public void onDelivery(MatchDeliveryEvent event) {
        Long jobId = service.queue(event);
        if (jobId != null) worker.processAsync(jobId);
    }
}
