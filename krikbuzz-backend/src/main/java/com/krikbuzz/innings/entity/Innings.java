package com.krikbuzz.innings.entity;

import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.player.entity.Player;
import com.krikbuzz.team.entity.Team;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "innings", uniqueConstraints = @UniqueConstraint(
        name = "uk_innings_match_number", columnNames = {"match_id", "innings_number"}),
        indexes = @Index(name = "idx_innings_match", columnList = "match_id"))
@Getter
@Setter
@NoArgsConstructor
public class Innings {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "innings_number", nullable = false)
    private Integer inningsNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batting_team_id", nullable = false)
    private Team battingTeam;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bowling_team_id", nullable = false)
    private Team bowlingTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_striker_id")
    private Player currentStriker;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_non_striker_id")
    private Player currentNonStriker;

    @Column(nullable = false)
    private Integer totalRuns = 0;

    @Column(nullable = false)
    private Integer totalWickets = 0;

    @Column(nullable = false)
    private Integer legalBalls = 0;

    @Column(nullable = false)
    private Integer extras = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InningsStatus status = InningsStatus.NOT_STARTED;

    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    @Version
    private Long version;
}
