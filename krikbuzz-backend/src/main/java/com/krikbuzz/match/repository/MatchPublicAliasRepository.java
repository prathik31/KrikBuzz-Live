package com.krikbuzz.match.repository;

import com.krikbuzz.match.entity.MatchPublicAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.Optional;

public interface MatchPublicAliasRepository extends JpaRepository<MatchPublicAlias, Long> {
    @EntityGraph(attributePaths = "match")
    Optional<MatchPublicAlias> findByPublicId(String publicId);
}
