package com.krikbuzz.prediction;

import com.krikbuzz.auth.entity.User;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.repository.MatchRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PredictionScoringServiceTest {
    @Mock
    private PredictionRepository predictions;
    @Mock
    private InningsRepository innings;
    @Mock
    private MatchRepository matches;

    @Test
    void awardsCorrectAdjacentAndIncorrectPointsOnce() {
        Match match = new Match();
        match.setId(2L);
        match.setStatus(MatchStatus.LIVE);
        Innings current = new Innings();
        current.setId(3L);
        current.setStatus(InningsStatus.IN_PROGRESS);
        List<Prediction> pending = new ArrayList<>();
        pending.add(prediction(match, 1L, RunBucket.ZERO_TO_FIVE));
        pending.add(prediction(match, 2L, RunBucket.SIX_TO_TEN));
        pending.add(prediction(match, 3L, RunBucket.ELEVEN_PLUS));

        when(predictions.findTop100ByScoredAtIsNullOrderByCreatedAtAsc())
                .thenAnswer(ignored -> pending.stream().filter(item -> item.getScoredAt() == null).toList());
        when(innings.findByMatchIdAndInningsNumber(2L, 1)).thenReturn(Optional.of(current));
        when(predictions.legalDeliveriesInOver(3L, 2)).thenReturn(6L);
        when(predictions.deliveriesInOver(3L, 2)).thenReturn(7L);
        when(predictions.totalRunsInOver(3L, 2)).thenReturn(5L);

        PredictionScoringService service = new PredictionScoringService(predictions, innings, matches);
        service.reconcileCompletedOvers();
        service.reconcileCompletedOvers();

        assertEquals(10, pending.get(0).getPoints());
        assertEquals(3, pending.get(1).getPoints());
        assertEquals(0, pending.get(2).getPoints());
        pending.forEach(item -> assertNotNull(item.getScoredAt()));
    }

    private Prediction prediction(Match match, Long userId, RunBucket bucket) {
        User user = new User();
        user.setId(userId);
        Prediction prediction = new Prediction();
        prediction.setMatch(match);
        prediction.setUser(user);
        prediction.setInningsNumber(1);
        prediction.setOverNumber(2);
        prediction.setBucket(bucket);
        return prediction;
    }
}
