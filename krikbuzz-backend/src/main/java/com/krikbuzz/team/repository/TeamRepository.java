package com.krikbuzz.team.repository;

import com.krikbuzz.team.entity.Team;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamRepository extends JpaRepository<Team, Long> {
    boolean existsByTeamNameIgnoreCase(String teamName);
    boolean existsByShortNameIgnoreCase(String shortName);
    boolean existsByTeamNameIgnoreCaseAndIdNot(String teamName, Long id);
    boolean existsByShortNameIgnoreCaseAndIdNot(String shortName, Long id);
    boolean existsByTeamNameIgnoreCaseOrShortNameIgnoreCase(String teamName, String shortName);
}
