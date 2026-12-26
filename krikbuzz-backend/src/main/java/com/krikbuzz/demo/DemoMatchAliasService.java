package com.krikbuzz.demo;

import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.entity.MatchPublicAlias;
import com.krikbuzz.match.repository.MatchPublicAliasRepository;
import com.krikbuzz.match.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class DemoMatchAliasService {
    private final MatchPublicAliasRepository aliases;
    private final MatchRepository matches;

    public DemoMatchAliasService(MatchPublicAliasRepository aliases, MatchRepository matches) {
        this.aliases = aliases;
        this.matches = matches;
    }

    @Transactional
    public void bind(Match match) {
        MatchPublicAlias alias = aliases.findByPublicId("demo").orElseGet(MatchPublicAlias::new);
        alias.setPublicId("demo");
        alias.setMatch(matches.getReferenceById(match.getId()));
        aliases.saveAndFlush(alias);
    }

    @Transactional(readOnly = true)
    public Optional<Match> resolve() {
        return aliases.findByPublicId("demo").map(alias -> alias.getMatch());
    }
}
