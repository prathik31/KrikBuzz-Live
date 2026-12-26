package com.krikbuzz.match.controller;

import com.krikbuzz.assistant.AskRequest;
import com.krikbuzz.assistant.AskResponse;
import com.krikbuzz.assistant.MatchQuestionService;
import com.krikbuzz.chat.ChatRequest;
import com.krikbuzz.chat.ChatResponse;
import com.krikbuzz.chat.ChatService;
import com.krikbuzz.commentary.CommentaryResponse;
import com.krikbuzz.commentary.CommentaryService;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.innings.dto.InningsResponse;
import com.krikbuzz.match.dto.*;
import com.krikbuzz.match.service.MatchQueryService;
import com.krikbuzz.match.service.MatchPublicIdResolver;
import com.krikbuzz.match.service.MatchService;
import com.krikbuzz.prediction.*;
import com.krikbuzz.ball.dto.OverSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/demo")
public class PublicDemoMatchController {
    private final MatchPublicIdResolver resolver;
    private final MatchService matches;
    private final MatchQueryService queries;
    private final PredictionService predictions;
    private final ChatService chat;
    private final CommentaryService commentary;
    private final MatchQuestionService questions;

    public PublicDemoMatchController(MatchPublicIdResolver resolver, MatchService matches,
                                     MatchQueryService queries, PredictionService predictions,
                                     ChatService chat, CommentaryService commentary,
                                     MatchQuestionService questions) {
        this.resolver = resolver;
        this.matches = matches;
        this.queries = queries;
        this.predictions = predictions;
        this.chat = chat;
        this.commentary = commentary;
        this.questions = questions;
    }

    @GetMapping
    public MatchResponse get() {
        return matches.get(resolver.resolve("demo"));
    }

    @GetMapping("/balls")
    public MatchBallReplayListResponse balls(@RequestParam(defaultValue = "0") long since) {
        return queries.replayBalls(resolver.resolve("demo"), since);
    }

    @GetMapping("/innings")
    public List<InningsResponse> innings() {
        return queries.inningsForMatch(resolver.resolve("demo"));
    }

    @GetMapping("/scorecard")
    public MatchScorecardResponse scorecard() {
        return queries.scorecard(resolver.resolve("demo"));
    }

    @GetMapping("/summary")
    public MatchSummaryResponse summary() {
        return queries.summary(resolver.resolve("demo"));
    }

    @GetMapping("/overs")
    public List<OverSummary> overs() {
        return queries.overs(resolver.resolve("demo"));
    }

    @PostMapping("/predictions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('FAN')")
    public PredictionResponse predict(@Valid @RequestBody PredictionRequest request,
                                      Authentication authentication) {
        return predictions.submit(resolver.resolve("demo"), authentication.getName(), request);
    }

    @GetMapping("/predictions/me")
    @PreAuthorize("hasRole('FAN')")
    public List<PredictionResponse> myPredictions(Authentication authentication) {
        return predictions.mine(resolver.resolve("demo"), authentication.getName());
    }

    @GetMapping("/leaderboard")
    public LeaderboardResponse leaderboard() {
        return predictions.leaderboard(resolver.resolve("demo"));
    }

    @PostMapping("/chat")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('FAN')")
    public ChatResponse sendChat(@Valid @RequestBody ChatRequest request, Authentication authentication) {
        return chat.send(resolver.resolve("demo"), authentication.getName(), request);
    }

    @GetMapping("/chat")
    public List<ChatResponse> chatHistory(@RequestParam(defaultValue = "100") int limit) {
        return chat.history(resolver.resolve("demo"), limit);
    }

    @GetMapping("/commentary")
    public List<CommentaryResponse> commentary(@RequestParam(defaultValue = "100") int limit) {
        return commentary.forMatch(resolver.resolve("demo"), limit);
    }

    @PostMapping("/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest request) {
        return questions.ask(resolver.resolve("demo"), request.question().trim());
    }
}
