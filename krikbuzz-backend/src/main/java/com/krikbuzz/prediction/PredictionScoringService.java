package com.krikbuzz.prediction;

import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.repository.MatchRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class PredictionScoringService {
    private static final Logger logger = LoggerFactory.getLogger(PredictionScoringService.class);
    private final PredictionRepository predictions;
    private final InningsRepository innings;
    private final MatchRepository matches;

    public PredictionScoringService(PredictionRepository predictions, InningsRepository innings,
                                    MatchRepository matches) {
        this.predictions = predictions;
        this.innings = innings;
        this.matches = matches;
    }

    @Scheduled(fixedDelayString = "${krikbuzz.predictions.reconcile-ms:3000}")
    @Transactional
    public void reconcileCompletedOvers() {
        for (Prediction prediction : predictions.findTop100ByScoredAtIsNullOrderByCreatedAtAsc()) {
            var match = prediction.getMatch();
            var inning = innings.findByMatchIdAndInningsNumber(match.getId(), prediction.getInningsNumber())
                    .orElse(null);
            if (inning == null) continue;
            long legalBalls = predictions.legalDeliveriesInOver(inning.getId(), prediction.getOverNumber());
            boolean inningEnded = inning.getStatus() != InningsStatus.IN_PROGRESS;
            boolean matchEnded = match.getStatus() == MatchStatus.COMPLETED
                    || match.getStatus() == MatchStatus.ABANDONED;
            if (legalBalls < 6 && !inningEnded && !matchEnded) continue;

            long deliveries = predictions.deliveriesInOver(inning.getId(), prediction.getOverNumber());
            if (deliveries == 0) {
                prediction.setPoints(0);
                prediction.setActualBucket(null);
            } else {
                long runs = predictions.totalRunsInOver(inning.getId(), prediction.getOverNumber());
                RunBucket actual = RunBucket.forRuns(runs);
                prediction.setActualBucket(actual);
                int distance = Math.abs(actual.ordinal() - prediction.getBucket().ordinal());
                prediction.setPoints(distance == 0 ? 10 : distance == 1 ? 3 : 0);
            }
            prediction.setScoredAt(LocalDateTime.now());
        }
    }
}
