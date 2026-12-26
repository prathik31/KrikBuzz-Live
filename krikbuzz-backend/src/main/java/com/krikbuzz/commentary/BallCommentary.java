package com.krikbuzz.commentary;

import com.krikbuzz.ball.entity.Ball;
import com.krikbuzz.match.entity.Match;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "ball_commentary", uniqueConstraints = @UniqueConstraint(
        name = "uk_ball_commentary_ball", columnNames = "ball_id"),
        indexes = @Index(name = "idx_ball_commentary_match_state", columnList = "match_id, state"))
@Getter
@Setter
@NoArgsConstructor
public class BallCommentary {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ball_id", nullable = false, unique = true)
    private Ball ball;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CommentaryState state = CommentaryState.PENDING;

    @Column(length = 500)
    private String text;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
