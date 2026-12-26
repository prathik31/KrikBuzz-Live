package com.krikbuzz.match.controller;

import com.krikbuzz.auth.controller.ApiExceptionHandler;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.match.dto.MatchBallReplayListResponse;
import com.krikbuzz.match.dto.MatchBallReplayResponse;
import com.krikbuzz.match.service.MatchQueryService;
import com.krikbuzz.match.service.MatchService;
import com.krikbuzz.match.service.MatchSimulatorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

@ExtendWith(MockitoExtension.class)
class MatchBallReplayControllerTest {
    @Mock
    private MatchService matchService;
    @Mock
    private MatchQueryService queryService;
    @Mock
    private MatchSimulatorService simulatorService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = standaloneSetup(new MatchController(matchService, queryService, simulatorService))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void returnsRequiredJsonShapeAndDefaultsSinceToZero() throws Exception {
        when(queryService.replayBalls(42L, 0)).thenReturn(new MatchBallReplayListResponse(List.of(
                new MatchBallReplayResponse(1L, 1, 1, 1, "Rohit Sharma", "Travis Head",
                        1, 0, "One run."))));

        mockMvc.perform(get("/api/matches/42/balls"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(1))
                .andExpect(jsonPath("$.balls[0].seq").value(1))
                .andExpect(jsonPath("$.balls[0].innings").value(1))
                .andExpect(jsonPath("$.balls[0].over").value(1))
                .andExpect(jsonPath("$.balls[0].ball").value(1))
                .andExpect(jsonPath("$.balls[0].striker").value("Rohit Sharma"))
                .andExpect(jsonPath("$.balls[0].bowler").value("Travis Head"))
                .andExpect(jsonPath("$.balls[0].runs").value(1))
                .andExpect(jsonPath("$.balls[0].wickets").value(0))
                .andExpect(jsonPath("$.balls[0].commentary").value("One run."));

        verify(queryService).replayBalls(42L, 0);
    }

    @Test
    void passesExplicitSinceAndUsesExistingNotFoundResponse() throws Exception {
        when(queryService.replayBalls(42L, 2)).thenReturn(new MatchBallReplayListResponse(List.of()));
        mockMvc.perform(get("/api/matches/42/balls").queryParam("since", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(0));
        verify(queryService).replayBalls(42L, 2);

        when(queryService.replayBalls(404L, 0))
                .thenThrow(new ResourceNotFoundException("Match 404 was not found"));
        mockMvc.perform(get("/api/matches/404/balls"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Match 404 was not found"))
                .andExpect(jsonPath("$.path").value("/api/matches/404/balls"));
    }
}
