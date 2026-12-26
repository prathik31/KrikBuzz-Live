package com.krikbuzz.krikbuzz_backend;

import com.krikbuzz.ball.dto.BallEvent;
import com.krikbuzz.ball.dto.DeliveryRequest;
import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.enums.PlayerRole;
import com.krikbuzz.common.enums.TossDecision;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.dto.MatchRequest;
import com.krikbuzz.match.service.MatchService;
import com.krikbuzz.player.dto.PlayerRequest;
import com.krikbuzz.player.dto.PlayerResponse;
import com.krikbuzz.player.service.PlayerService;
import com.krikbuzz.scoring.service.ScoringService;
import com.krikbuzz.team.dto.TeamRequest;
import com.krikbuzz.team.dto.TeamResponse;
import com.krikbuzz.team.service.TeamService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@AutoConfigureMockMvc
@Transactional
class KrikbuzzBackendApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private TeamService teamService;

	@Autowired
	private PlayerService playerService;

	@Autowired
	private MatchService matchService;

	@Autowired
	private InningsRepository inningsRepository;

	@Autowired
	private BallRepository ballRepository;

	@Autowired
	private ScoringService scoringService;

	@Test
	void contextLoads() {
	}

	@Test
	void healthEndpointIsPublic() throws Exception {
		mockMvc.perform(get("/api/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));
	}

	@Test
	void protectedEndpointRejectsUnauthenticatedRequests() throws Exception {
		mockMvc.perform(get("/api/matches"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void signupAndLoginReturnFanAuthenticationResponses() throws Exception {
		String email = "signup-" + UUID.randomUUID() + "@example.com";

		mockMvc.perform(post("/api/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"Prathik","email":"%s","password":"test123"}
								""".formatted(email)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("Prathik"))
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.role").value("FAN"))
				.andExpect(jsonPath("$.token").isNotEmpty());

		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"test123"}
								""".formatted(email)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.role").value("FAN"))
				.andExpect(jsonPath("$.token").isNotEmpty());
	}

	@Test
	void mysqlPersistsTeamPlayerMatchInningsAndBallRelationships() {
		String suffix = UUID.randomUUID().toString().substring(0, 6);
		TeamResponse battingTeam = teamService.create(
				new TeamRequest("Integration Batting " + suffix, "IB" + suffix, "India", null));
		TeamResponse bowlingTeam = teamService.create(
				new TeamRequest("Integration Bowling " + suffix, "IBO" + suffix, "India", null));
		PlayerResponse striker = playerService.create(new PlayerRequest(
				"Integration Striker", "India", PlayerRole.BATSMAN, "Right-hand", null, 1, battingTeam.id()));
		PlayerResponse nonStriker = playerService.create(new PlayerRequest(
				"Integration Non-Striker", "India", PlayerRole.BATSMAN, "Left-hand", null, 2, battingTeam.id()));
		PlayerResponse bowler = playerService.create(new PlayerRequest(
				"Integration Bowler", "India", PlayerRole.BOWLER, null, "Right-arm", 1, bowlingTeam.id()));

		var match = matchService.create(new MatchRequest(
				"Integration Match " + suffix, battingTeam.id(), bowlingTeam.id(), "Test Ground",
				MatchType.T20, 20, battingTeam.id(), TossDecision.BAT, LocalDateTime.now()));
		matchService.start(match.id());

		Innings firstInnings = inningsRepository.findByMatchIdAndInningsNumber(match.id(), 1).orElseThrow();
		BallEvent event = scoringService.recordDelivery(firstInnings.getId(), new DeliveryRequest(
				striker.id(), nonStriker.id(), bowler.id(), 1, 0,
				ExtraType.NONE, WicketType.NONE, null, "Integration single"));

		var savedBall = ballRepository.findByInningsIdOrderBySequenceNumberAsc(firstInnings.getId()).get(0);
		assertEquals(battingTeam.id(), firstInnings.getBattingTeam().getId());
		assertEquals(bowlingTeam.id(), firstInnings.getBowlingTeam().getId());
		assertEquals(1, firstInnings.getTotalRuns());
		assertEquals(1L, savedBall.getSequenceNumber());
		assertEquals(event.sequenceNumber(), savedBall.getSequenceNumber());
		assertEquals(striker.id(), savedBall.getStriker().getId());
	}
}
