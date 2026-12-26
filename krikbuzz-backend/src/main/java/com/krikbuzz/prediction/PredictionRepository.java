package com.krikbuzz.prediction;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
    boolean existsByMatchIdAndUserIdAndInningsNumberAndOverNumber(
            Long matchId, Long userId, Integer inningsNumber, Integer overNumber);

    @Query("""
            select p from Prediction p
            join fetch p.user
            join fetch p.match
            where p.match.id = :matchId and p.user.id = :userId
            order by p.inningsNumber, p.overNumber
            """)
    List<Prediction> findMine(@Param("matchId") Long matchId, @Param("userId") Long userId);

    @Query("""
            select count(b) from Ball b
            where b.innings.id = :inningsId and b.overNumber >= :overNumber
            """)
    long countDeliveriesFromOver(@Param("inningsId") Long inningsId, @Param("overNumber") Integer overNumber);

    @Query("""
            select coalesce(sum(b.totalRuns), 0) from Ball b
            where b.innings.id = :inningsId and b.overNumber = :overNumber
            """)
    Long totalRunsInOver(@Param("inningsId") Long inningsId, @Param("overNumber") Integer overNumber);

    @Query("""
            select count(b) from Ball b
            where b.innings.id = :inningsId and b.overNumber = :overNumber and b.legalDelivery = true
            """)
    long legalDeliveriesInOver(@Param("inningsId") Long inningsId, @Param("overNumber") Integer overNumber);

    @Query("""
            select count(b) from Ball b
            where b.innings.id = :inningsId and b.overNumber = :overNumber
            """)
    long deliveriesInOver(@Param("inningsId") Long inningsId, @Param("overNumber") Integer overNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Prediction> findTop100ByScoredAtIsNullOrderByCreatedAtAsc();

    @Query("""
            select p.user.id as userId, p.user.name as name,
                   coalesce(sum(p.points), 0) as points,
                   sum(case when p.points = 10 then 1 else 0 end) as correctPredictions,
                   count(p.id) as totalPredictions
            from Prediction p
            where p.match.id = :matchId
            group by p.user.id, p.user.name
            order by points desc, correctPredictions desc, name asc
            """)
    List<LeaderboardProjection> leaderboard(@Param("matchId") Long matchId);

    interface LeaderboardProjection {
        Long getUserId();
        String getName();
        Long getPoints();
        Long getCorrectPredictions();
        Long getTotalPredictions();
    }
}
