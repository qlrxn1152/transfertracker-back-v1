package com.dhoon.transfertracker.internal.core.domain;

import com.dhoon.transfertracker.internal.team.domain.Team;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "core_post_team",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_core_post_team", columnNames = {"core_post_id", "team_id"})
        },
        indexes = {
                @Index(name = "idx_core_post_team_team_id", columnList = "team_id")
        }
)
public class CorePostTeam {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "core_post_team_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "core_post_id", nullable = false)
    private CorePost corePost;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;





    public static CorePostTeam create(CorePost corePost, Team team) {
        return new CorePostTeam(corePost, team);
    }

    private CorePostTeam(CorePost corePost, Team team) {

        if (corePost == null) {
            throw new IllegalArgumentException("올바르지 않은 corePost 값입니다.");
        }

        if (team == null) {
            throw new IllegalArgumentException("올바르지 않은 team 값입니다.");
        }

        this.corePost = corePost;
        this.team = team;
    }
}
