package com.krikbuzz.player.entity;

import com.krikbuzz.common.enums.PlayerRole;
import com.krikbuzz.team.entity.Team;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "players",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_player_team_jersey",
                columnNames = {"team_id", "jersey_number"}),
        indexes = @Index(name = "idx_player_team", columnList = "team_id"))
@Getter
@Setter
@NoArgsConstructor
public class Player {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, length = 100)
    private String country;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PlayerRole role;

    @Column(length = 80)
    private String battingStyle;

    @Column(length = 80)
    private String bowlingStyle;

    private Integer jerseyNumber;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean archived;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
