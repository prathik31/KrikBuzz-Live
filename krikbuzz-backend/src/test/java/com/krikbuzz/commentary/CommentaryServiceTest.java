package com.krikbuzz.commentary;

import com.krikbuzz.ball.entity.Ball;
import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.match.entity.Match;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentaryServiceTest {
    @Mock
    private BallCommentaryRepository repository;
    @Mock
    private CommentaryProvider provider;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Test
    void persistsProviderCommentaryForTheRecordedBall() {
        BallCommentary job = pendingJob();
        when(repository.findByIdForUpdate(9L)).thenReturn(Optional.of(job));
        when(repository.findBallWithPlayers(4L)).thenReturn(Optional.of(job.getBall()));
        when(provider.generate(any(DeliveryFacts.class))).thenReturn("Rohit drives Head for four.");
        when(repository.saveAndFlush(job)).thenReturn(job);

        new CommentaryService(repository, provider, eventPublisher).process(9L);

        assertEquals(CommentaryState.READY, job.getState());
        assertEquals("Rohit drives Head for four.", job.getText());
        verify(eventPublisher).publishEvent(any(CommentaryResponse.class));
    }

    @Test
    void usesDeterministicStoredFactsWhenTheProviderFails() {
        BallCommentary job = pendingJob();
        when(repository.findByIdForUpdate(9L)).thenReturn(Optional.of(job));
        when(repository.findBallWithPlayers(4L)).thenReturn(Optional.of(job.getBall()));
        when(provider.generate(any(DeliveryFacts.class))).thenThrow(new IllegalStateException("offline"));
        when(repository.saveAndFlush(job)).thenReturn(job);

        new CommentaryService(repository, provider, eventPublisher).process(9L);

        assertEquals("Rohit hits Head for four.", job.getText());
        assertEquals(CommentaryState.READY, job.getState());
    }

    private BallCommentary pendingJob() {
        Match match = new Match();
        match.setId(2L);
        Ball ball = new Ball();
        ball.setId(4L);
        ball.setMatch(match);
        ball.setOverNumber(1);
        ball.setBallNumber(3);
        ball.setBatsmanRuns(4);
        ball.setExtraRuns(0);
        ball.setTotalRuns(4);
        ball.setExtraType(ExtraType.NONE);
        ball.setWicketType(WicketType.NONE);
        var striker = new com.krikbuzz.player.entity.Player();
        striker.setFullName("Rohit");
        var bowler = new com.krikbuzz.player.entity.Player();
        bowler.setFullName("Head");
        ball.setStriker(striker);
        ball.setBowler(bowler);
        BallCommentary job = new BallCommentary();
        job.setId(9L);
        job.setBall(ball);
        job.setMatch(match);
        job.setState(CommentaryState.PENDING);
        return job;
    }
}
