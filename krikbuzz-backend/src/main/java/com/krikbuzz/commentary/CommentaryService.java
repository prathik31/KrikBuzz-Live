package com.krikbuzz.commentary;

import com.krikbuzz.ball.entity.Ball;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.match.dto.MatchDeliveryEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CommentaryService {
    private static final Logger logger = LoggerFactory.getLogger(CommentaryService.class);
    private final BallCommentaryRepository repository;
    private final CommentaryProvider provider;
    private final ApplicationEventPublisher eventPublisher;

    public CommentaryService(BallCommentaryRepository repository, CommentaryProvider provider,
                             ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.provider = provider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Long queue(MatchDeliveryEvent event) {
        Long ballId = event.delivery().id();
        repository.createPendingIfMissing(ballId, event.matchId());
        return repository.findByBallId(ballId).map(BallCommentary::getId).orElse(null);
    }

    @Transactional
    public List<Long> recoverMissingJobs() {
        List<Long> queued = new java.util.ArrayList<>();
        for (Long ballId : repository.findBallIdsWithoutCommentary(PageRequest.of(0, 100))) {
            var ball = repository.findBallWithPlayers(ballId).orElse(null);
            if (ball == null) continue;
            repository.createPendingIfMissing(ballId, ball.getMatch().getId());
            repository.findByBallId(ballId).map(BallCommentary::getId).ifPresent(queued::add);
        }
        return queued;
    }

    @Transactional(readOnly = true)
    public List<Long> pendingJobs() {
        return repository.findTop100ByStateOrderByIdAsc(CommentaryState.PENDING)
                .stream().map(BallCommentary::getId).toList();
    }

    @Transactional(readOnly = true)
    public List<CommentaryResponse> forMatch(Long matchId, int limit) {
        if (!repository.existsByMatchId(matchId)) {
            throw new com.krikbuzz.common.exception.ResourceNotFoundException("Match " + matchId + " was not found");
        }
        return repository.findForMatch(matchId, CommentaryState.READY,
                        PageRequest.of(0, Math.min(Math.max(limit, 1), 200)))
                .stream().map(CommentaryResponse::from).toList();
    }

    @Transactional
    public void process(Long jobId) {
        BallCommentary job = repository.findByIdForUpdate(jobId).orElse(null);
        if (job == null || job.getState() == CommentaryState.READY) return;
        Ball ball = repository.findBallWithPlayers(job.getBall().getId()).orElse(null);
        if (ball == null) return;
        DeliveryFacts facts = new DeliveryFacts(ball.getStriker().getFullName(), ball.getBowler().getFullName(),
                ball.getBatsmanRuns(), ball.getExtraRuns(), ball.getTotalRuns(), ball.getExtraType().name(),
                ball.getWicketType().name(), ball.getOverNumber(), ball.getBallNumber());
        String text;
        try {
            text = provider.generate(facts);
        } catch (RuntimeException exception) {
            logger.warn("Commentary provider failed for match {} sequence {}; using deterministic commentary",
                    ball.getMatch().getId(), ball.getSequenceNumber());
            text = fallback(facts);
        }
        job.setText(text);
        job.setState(CommentaryState.READY);
        BallCommentary saved = repository.saveAndFlush(job);
        eventPublisher.publishEvent(CommentaryResponse.from(saved));
    }

    private String fallback(DeliveryFacts facts) {
        if (!WicketType.NONE.name().equals(facts.wicketType())) {
            return "Wicket: " + facts.batter() + " dismissed (" + facts.wicketType().toLowerCase().replace('_', ' ') + ").";
        }
        if (facts.batterRuns() == 4) return facts.batter() + " hits " + facts.bowler() + " for four.";
        if (facts.batterRuns() == 6) return facts.batter() + " hits " + facts.bowler() + " for six.";
        if (facts.totalRuns() == 0) return facts.batter() + " plays out " + facts.bowler() + "'s delivery.";
        return facts.batter() + " adds " + facts.totalRuns() + " run"
                + (facts.totalRuns() == 1 ? "" : "s") + " off " + facts.bowler() + ".";
    }

}
