package com.krikbuzz.commentary;

import com.krikbuzz.ball.entity.Ball;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface BallCommentaryRepository extends JpaRepository<BallCommentary, Long> {
    boolean existsByBallId(Long ballId);
    boolean existsByMatchId(Long matchId);
    Optional<BallCommentary> findByBallId(Long ballId);

    @Modifying
    @Transactional
    @Query(value = """
            insert into ball_commentary (ball_id, match_id, state, created_at)
            values (:ballId, :matchId, 'PENDING', current_timestamp)
            on duplicate key update ball_id = values(ball_id)
            """, nativeQuery = true)
    int createPendingIfMissing(@Param("ballId") Long ballId, @Param("matchId") Long matchId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from BallCommentary c where c.id = :id")
    Optional<BallCommentary> findByIdForUpdate(@Param("id") Long id);

    List<BallCommentary> findTop100ByStateOrderByIdAsc(CommentaryState state);

    @Query("""
            select b.id from Ball b
            where not exists (select c.id from BallCommentary c where c.ball.id = b.id)
            order by b.createdAt, b.id
            """)
    List<Long> findBallIdsWithoutCommentary(Pageable pageable);

    @Query("""
            select c from BallCommentary c
            join fetch c.ball
            join fetch c.match
            where c.match.id = :matchId and c.state = :state
            order by c.ball.sequenceNumber
            """)
    List<BallCommentary> findForMatch(@Param("matchId") Long matchId,
                                      @Param("state") CommentaryState state, Pageable pageable);

    @Query("select b from Ball b join fetch b.striker join fetch b.bowler where b.id = :ballId")
    Optional<Ball> findBallWithPlayers(@Param("ballId") Long ballId);
}
