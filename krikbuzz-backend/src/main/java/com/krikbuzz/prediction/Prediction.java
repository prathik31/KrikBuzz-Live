package com.krikbuzz.prediction;

import com.krikbuzz.auth.entity.User;
import com.krikbuzz.match.entity.Match;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "predictions",
        uniqueConstraints = @UniqueConstraint(name = "uk_prediction_match_user_innings_over",
                columnNames = {"match_id", "user_id", "innings_number", "over_number"}),
        indexes = @Index(name = "idx_prediction_match_scored", columnList = "match_id, scored_at"))
@Getter
@Setter
@NoArgsConstructor
public class Prediction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "innings_number", nullable = false)
    private Integer inningsNumber;

    @Column(name = "over_number", nullable = false)
    private Integer overNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RunBucket bucket;

    @Enumerated(EnumType.STRING)
    @Column(name = "actual_bucket", length = 20)
    private RunBucket actualBucket;

    @Column(nullable = false)
    private Integer points = 0;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime scoredAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
