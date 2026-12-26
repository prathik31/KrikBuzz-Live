package com.krikbuzz.player.repository;

import com.krikbuzz.player.entity.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlayerRepository extends JpaRepository<Player, Long> {
    List<Player> findAllByOrderByIdAsc();
    List<Player> findByTeamIdOrderByIdAsc(Long teamId);
    boolean existsByTeamIdAndJerseyNumber(Long teamId, Integer jerseyNumber);
    boolean existsByTeamIdAndJerseyNumberAndIdNot(Long teamId, Integer jerseyNumber, Long id);
    long countByTeamId(Long teamId);
}
