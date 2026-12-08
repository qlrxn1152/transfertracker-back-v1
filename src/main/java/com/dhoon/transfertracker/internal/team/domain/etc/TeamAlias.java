package com.dhoon.transfertracker.internal.team.domain.etc;

import com.dhoon.transfertracker.internal.team.domain.Team;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import com.dhoon.transfertracker.etc.mapping.EntityNameNormalizer;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "team_alias")
public class TeamAlias {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "alias_id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;
    @Column(name = "alias_name", nullable = false)
    private String aliasName;
    @Column(name = "normalized_name", nullable = false)
    private String normalizedName;

    public static TeamAlias of(Team entity, String name) {
        String key = EntityNameNormalizer.normalize(name);
        if (key.isBlank() || name.length() > 255 || key.length() > 255) throw new IllegalArgumentException("Invalid alias");
        TeamAlias alias = new TeamAlias();
        alias.team = java.util.Objects.requireNonNull(entity);
        alias.aliasName = name.strip();
        alias.normalizedName = key;
        return alias;
    }
}
