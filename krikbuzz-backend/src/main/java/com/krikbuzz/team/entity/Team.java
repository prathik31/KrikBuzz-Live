package com.krikbuzz.team.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "teams", uniqueConstraints = {
        @UniqueConstraint(name = "uk_team_name", columnNames = "team_name"),
        @UniqueConstraint(name = "uk_team_short_name", columnNames = "short_name")
})
@Getter
@Setter
@NoArgsConstructor
public class Team {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_name", nullable = false, length = 120)
    private String teamName;

    @Column(name = "short_name", nullable = false, length = 12)
    private String shortName;

    @Column(nullable = false, length = 100)
    private String country;

    @Column(length = 500)
    private String logoUrl;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean archived;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
