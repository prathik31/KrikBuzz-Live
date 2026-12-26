package com.krikbuzz.prediction;

import com.krikbuzz.auth.entity.User;
import com.krikbuzz.auth.repository.UserRepository;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.repository.MatchRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class PredictionService {
    private final PredictionRepository predictions;
    private final MatchRepository matches;
    private final InningsRepository innings;
    private final UserRepository users;

    public PredictionService(PredictionRepository predictions, MatchRepository matches,
                             InningsRepository innings, UserRepository users) {
        this.predictions = predictions;
        this.matches = matches;
        this.innings = innings;
        this.users = users;
    }

    @Transactional
    public PredictionResponse submit(Long matchId, String email, PredictionRequest request) {
        Match match = matches.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match " + matchId + " was not found"));
        if (match.getStatus() != MatchStatus.LIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Predictions are only open during a live match");
        }
        RunBucket bucket;
        try {
            bucket = RunBucket.fromLabel(request.bucket());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
        }

        Innings current = innings.findByMatchIdAndInningsNumber(matchId, request.innings())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "The requested innings has not started"));
        if (current.getStatus() != InningsStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The requested innings is complete");
        }
        if (match.getTotalOvers() != null && request.over() > match.getTotalOvers()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Over exceeds the match allocation");
        }
        if (predictions.countDeliveriesFromOver(current.getId(), request.over()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Predictions for this over are locked");
        }
        User user = users.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user was not found"));
        if (predictions.existsByMatchIdAndUserIdAndInningsNumberAndOverNumber(
                matchId, user.getId(), request.innings(), request.over())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A prediction already exists for this innings and over");
        }
        Prediction prediction = new Prediction();
        prediction.setMatch(match);
        prediction.setUser(user);
        prediction.setInningsNumber(request.innings());
        prediction.setOverNumber(request.over());
        prediction.setBucket(bucket);
        prediction.setPoints(0);
        return toResponse(predictions.saveAndFlush(prediction), false);
    }

    @Transactional(readOnly = true)
    public List<PredictionResponse> mine(Long matchId, String email) {
        if (!matches.existsById(matchId)) throw new ResourceNotFoundException("Match " + matchId + " was not found");
        User user = users.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user was not found"));
        List<PredictionResponse> result = new ArrayList<>();
        for (Prediction prediction : predictions.findMine(matchId, user.getId())) {
            Innings row = innings.findByMatchIdAndInningsNumber(matchId, prediction.getInningsNumber())
                    .orElse(null);
            boolean locked = prediction.getScoredAt() != null || row == null
                    || row.getStatus() != InningsStatus.IN_PROGRESS
                    || predictions.countDeliveriesFromOver(row.getId(), prediction.getOverNumber()) > 0;
            result.add(toResponse(prediction, locked));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse leaderboard(Long matchId) {
        if (!matches.existsById(matchId)) throw new ResourceNotFoundException("Match " + matchId + " was not found");
        List<PredictionRepository.LeaderboardProjection> rows = predictions.leaderboard(matchId);
        List<LeaderboardResponse.Entry> result = new ArrayList<>(rows.size());
        long previousPoints = Long.MIN_VALUE;
        int rank = 0;
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            long points = row.getPoints() == null ? 0 : row.getPoints();
            if (points != previousPoints) rank = i + 1;
            result.add(new LeaderboardResponse.Entry(rank, row.getUserId(), row.getName(), points,
                    row.getCorrectPredictions() == null ? 0 : row.getCorrectPredictions(),
                    row.getTotalPredictions() == null ? 0 : row.getTotalPredictions()));
            previousPoints = points;
        }
        return new LeaderboardResponse(result);
    }

    private PredictionResponse toResponse(Prediction prediction, boolean locked) {
        return new PredictionResponse(prediction.getId(), prediction.getMatch().getId(),
                prediction.getInningsNumber(), prediction.getOverNumber(), prediction.getBucket().label(),
                prediction.getActualBucket() == null ? null : prediction.getActualBucket().label(),
                prediction.getPoints(), locked, prediction.getCreatedAt(), prediction.getScoredAt());
    }
}
