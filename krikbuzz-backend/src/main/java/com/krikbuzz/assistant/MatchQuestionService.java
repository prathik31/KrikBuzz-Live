package com.krikbuzz.assistant;

import com.krikbuzz.ball.dto.BallResponse;
import com.krikbuzz.ball.dto.OverSummary;
import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.service.MatchQueryService;
import com.krikbuzz.match.service.MatchService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;

@Service
public class MatchQuestionService {
    private static final String UNKNOWN = "I don't have enough match data to answer that question.";

    private final MatchService matches;
    private final MatchQueryService queries;
    private final InningsRepository innings;
    private final BallRepository balls;

    public MatchQuestionService(MatchService matches, MatchQueryService queries,
                                InningsRepository innings, BallRepository balls) {
        this.matches = matches;
        this.queries = queries;
        this.innings = innings;
        this.balls = balls;
    }

    @Transactional(readOnly = true)
    public AskResponse ask(Long matchId, String question) {
        matches.requireMatch(matchId);
        String normalized = question.toLowerCase(Locale.ROOT);
        var scorecard = queries.scorecard(matchId);
        Innings current = innings.findFirstByMatchIdAndStatusOrderByInningsNumberDesc(
                matchId, InningsStatus.IN_PROGRESS)
                .orElseGet(() -> {
                    var completed = innings.findByMatchIdOrderByInningsNumberAsc(matchId);
                    return completed.isEmpty() ? null : completed.get(completed.size() - 1);
                });

        if (normalized.contains("top scorer") || normalized.contains("most runs")) {
            return scorecard.innings().stream().flatMap(item -> item.batting().stream())
                    .max(Comparator.comparingInt(row -> row.runs() == null ? 0 : row.runs()))
                    .map(row -> new AskResponse("The top scorer is " + row.playerName()
                            + " with " + row.runs() + " runs."))
                    .orElse(new AskResponse(UNKNOWN));
        }
        if (normalized.contains("most wickets") || normalized.contains("top wicket")) {
            return scorecard.innings().stream().flatMap(item -> item.bowling().stream())
                    .max(Comparator.comparingInt(row -> row.wickets() == null ? 0 : row.wickets()))
                    .map(row -> new AskResponse(row.playerName() + " has taken the most wickets: "
                            + row.wickets() + "."))
                    .orElse(new AskResponse(UNKNOWN));
        }
        if (normalized.contains("run rate") || normalized.contains("runrate")) {
            if (current == null) return new AskResponse(UNKNOWN);
            return new AskResponse("The current run rate is "
                    + scorecard.innings().stream()
                    .filter(item -> item.score().innings().id().equals(current.getId()))
                    .map(item -> item.score().runRate()).findFirst().orElse(0.0) + ".");
        }
        if (normalized.contains("required") && normalized.contains("run")) {
            if (current == null) return new AskResponse(UNKNOWN);
            Integer target = targetForCurrent(matchId, current);
            if (target == null) return new AskResponse(UNKNOWN);
            return new AskResponse(Math.max(0, target - current.getTotalRuns()) + " runs are required.");
        }
        if (normalized.contains("target")) {
            if (current == null) return new AskResponse(UNKNOWN);
            Integer target = targetForCurrent(matchId, current);
            return target == null ? new AskResponse(UNKNOWN) : new AskResponse("The target is " + target + ".");
        }
        if (normalized.contains("wicket")) {
            if (current == null) return new AskResponse(UNKNOWN);
            return new AskResponse(current.getTotalWickets() + " wickets have fallen.");
        }
        if (normalized.contains("who") && (normalized.contains("batting") || normalized.contains("bat"))) {
            if (current == null || current.getCurrentStriker() == null || current.getCurrentNonStriker() == null) {
                return new AskResponse(UNKNOWN);
            }
            return new AskResponse("At the crease are " + current.getCurrentStriker().getFullName()
                    + " and " + current.getCurrentNonStriker().getFullName() + ".");
        }
        if (normalized.contains("who") && normalized.contains("bowl")) {
            if (current == null) return new AskResponse(UNKNOWN);
            int currentOver = current.getLegalBalls() / 6 + 1;
            return balls.findFirstByInningsIdOrderBySequenceNumberDesc(current.getId())
                    .filter(ball -> ball.getOverNumber() == currentOver)
                    .map(ball -> new AskResponse(ball.getBowler().getFullName() + " is bowling."))
                    .orElse(new AskResponse(UNKNOWN));
        }
        if (normalized.contains("previous over") || normalized.contains("last over")) {
            if (current == null) return new AskResponse(UNKNOWN);
            int currentOver = current.getLegalBalls() / 6 + 1;
            Optional<OverSummary> previous = queries.overs(matchId).stream()
                    .filter(over -> over.inningsId().equals(current.getId()) && over.overNumber() < currentOver)
                    .max(Comparator.comparingInt(OverSummary::overNumber));
            return previous.map(over -> new AskResponse("The previous over (" + over.overNumber()
                    + ") produced " + over.runs() + " runs and " + over.wickets() + " wickets."))
                    .orElse(new AskResponse(UNKNOWN));
        }
        if (normalized.contains("current score") || normalized.contains("score")) {
            if (current == null) return new AskResponse(UNKNOWN);
            return new AskResponse(current.getBattingTeam().getTeamName() + " are "
                    + current.getTotalRuns() + "/" + current.getTotalWickets()
                    + " after " + current.getLegalBalls() / 6 + "."
                    + current.getLegalBalls() % 6 + " overs.");
        }
        return new AskResponse(UNKNOWN);
    }

    private Integer targetForCurrent(Long matchId, Innings current) {
        return current.getInningsNumber() == 2
                ? innings.findByMatchIdAndInningsNumber(matchId, 1)
                    .map(first -> first.getTotalRuns() + 1).orElse(null)
                : null;
    }
}
