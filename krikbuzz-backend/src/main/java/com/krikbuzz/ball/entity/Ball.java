package com.krikbuzz.ball.entity;

import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.player.entity.Player;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "balls",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_ball_match_sequence", columnNames = {"match_id", "sequence_number"}),
        indexes = {
                @Index(name = "idx_ball_innings_sequence", columnList = "innings_id, sequence_number"),
                @Index(name = "idx_ball_match_over", columnList = "match_id, over_number")
        })
@Getter
@Setter
@NoArgsConstructor
public class Ball {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sequence_number", nullable = false)
    private Long sequenceNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "innings_id", nullable = false)
    private Innings innings;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "over_number", nullable = false)
    private Integer overNumber;

    @Column(name = "ball_number", nullable = false)
    private Integer ballNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "striker_id", nullable = false)
    private Player striker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "non_striker_id", nullable = false)
    private Player nonStriker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bowler_id", nullable = false)
    private Player bowler;

    @Column(nullable = false)
    private Integer batsmanRuns;

    @Column(nullable = false)
    private Integer extraRuns;

    @Column(nullable = false)
    private Integer totalRuns;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExtraType extraType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WicketType wicketType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wicket_player_id")
    private Player wicketPlayer;

    @Column(name = "legal_delivery", nullable = false)
    private Boolean legalDelivery;

    @Column(length = 500)
    private String commentary;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
