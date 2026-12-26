package com.krikbuzz.innings.repository;

import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.innings.entity.Innings;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InningsRepository extends JpaRepository<Innings, Long> {
    List<Innings> findByMatchIdOrderByInningsNumberAsc(Long matchId);
    Optional<Innings> findByMatchIdAndInningsNumber(Long matchId, Integer inningsNumber);
    long countByMatchId(Long matchId);
    long countByBattingTeamIdOrBowlingTeamId(Long battingTeamId, Long bowlingTeamId);

    @Query("select i.match.id from Innings i where i.id = :inningsId")
    Optional<Long> findMatchIdByInningsId(@Param("inningsId") Long inningsId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Innings i where i.id = :id")
    Optional<Innings> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"battingTeam", "bowlingTeam", "currentStriker", "currentNonStriker"})
    Optional<Innings> findFirstByMatchIdAndStatusOrderByInningsNumberDesc(Long matchId, InningsStatus status);
}
