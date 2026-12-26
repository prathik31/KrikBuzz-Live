package com.krikbuzz.ball.repository;

import com.krikbuzz.ball.entity.Ball;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, Long> {
    List<Ball> findByInningsIdOrderBySequenceNumberAsc(Long inningsId);
    @EntityGraph(attributePaths = {"innings", "striker", "bowler"})
    List<Ball> findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
            Long matchId, Long sequenceNumber);
    @EntityGraph(attributePaths = {"bowler"})
    Optional<Ball> findFirstByInningsIdOrderBySequenceNumberDesc(Long inningsId);
    Optional<Ball> findFirstByMatchIdOrderBySequenceNumberDesc(Long matchId);
    long countByMatchId(Long matchId);
    long countByStrikerIdOrNonStrikerIdOrBowlerIdOrWicketPlayerId(
            Long strikerId, Long nonStrikerId, Long bowlerId, Long wicketPlayerId);
}
