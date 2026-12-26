package com.krikbuzz.match.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "match_public_aliases", uniqueConstraints = @UniqueConstraint(
        name = "uk_match_public_alias", columnNames = "public_id"))
@Getter
@Setter
@NoArgsConstructor
public class MatchPublicAlias {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, length = 80)
    private String publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;
}
