package com.krikbuzz.prediction;

import com.krikbuzz.auth.entity.User;
import com.krikbuzz.auth.repository.UserRepository;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.repository.MatchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PredictionServiceTest {
    @Mock
    private PredictionRepository predictions;
    @Mock
    private MatchRepository matches;
    @Mock
    private InningsRepository innings;
    @Mock
    private UserRepository users;

    private PredictionService service;
    private Match match;
    private Innings currentInnings;
    private User fan;

    @BeforeEach
    void setUp() {
        service = new PredictionService(predictions, matches, innings, users);
        match = new Match();
        match.setId(8L);
        match.setTotalOvers(20);
        match.setStatus(MatchStatus.LIVE);
        currentInnings = new Innings();
        currentInnings.setId(19L);
        currentInnings.setInningsNumber(1);
        currentInnings.setStatus(InningsStatus.IN_PROGRESS);
        fan = new User();
        fan.setId(4L);
        fan.setEmail("fan@example.com");
        when(matches.findByIdForUpdate(8L)).thenReturn(Optional.of(match));
        when(innings.findByMatchIdAndInningsNumber(8L, 1)).thenReturn(Optional.of(currentInnings));
    }

    @Test
    void savesAValidPredictionAgainstTheAuthenticatedFan() {
        when(predictions.countDeliveriesFromOver(19L, 4)).thenReturn(0L);
        when(users.findByEmail("fan@example.com")).thenReturn(Optional.of(fan));
        when(predictions.existsByMatchIdAndUserIdAndInningsNumberAndOverNumber(8L, 4L, 1, 4))
                .thenReturn(false);
        when(predictions.saveAndFlush(any(Prediction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PredictionResponse response = service.submit(8L, "fan@example.com",
                new PredictionRequest(1, 4, "6-10"));

        assertEquals(8L, response.matchId());
        assertEquals("6-10", response.bucket());
        assertEquals(4, response.over());
        verify(predictions).saveAndFlush(any(Prediction.class));
    }

    @Test
    void rejectsDuplicatePredictionsBeforeSaving() {
        when(predictions.countDeliveriesFromOver(19L, 4)).thenReturn(0L);
        when(users.findByEmail("fan@example.com")).thenReturn(Optional.of(fan));
        when(predictions.existsByMatchIdAndUserIdAndInningsNumberAndOverNumber(8L, 4L, 1, 4))
                .thenReturn(true);

        assertThrows(ResponseStatusException.class, () -> service.submit(8L, "fan@example.com",
                new PredictionRequest(1, 4, "0-5")));

        verify(predictions, never()).saveAndFlush(any(Prediction.class));
    }

    @Test
    void rejectsAPredictionAfterTheFirstDeliveryOfItsOver() {
        when(predictions.countDeliveriesFromOver(19L, 4)).thenReturn(1L);

        assertThrows(ResponseStatusException.class, () -> service.submit(8L, "fan@example.com",
                new PredictionRequest(1, 4, "0-5")));

        verify(predictions, never()).saveAndFlush(any(Prediction.class));
    }
}
