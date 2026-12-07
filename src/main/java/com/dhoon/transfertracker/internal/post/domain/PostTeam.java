package com.dhoon.transfertracker.internal.post.domain;

import com.dhoon.transfertracker.internal.team.domain.Team;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(
        name = "post_team",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_post_team_team_post", columnNames = {"team_id", "post_id"})
        },
        indexes = {
                @Index(name = "idx_post_team_post", columnList = "post_id"),
                @Index(name = "idx_post_team_team_created_post", columnList = "team_id, post_created_at DESC, post_id DESC")
        }
)
public class PostTeam {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "post_team_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

    @Column(name = "post_created_at", nullable = false, updatable = false)
    private Instant postCreatedAt;


    public static PostTeam postAssignTeam(Team team, Post post) {
        return new PostTeam(team, post);
    }

    private PostTeam(Team team, Post post) {

        if (post == null) {
            throw new IllegalArgumentException("올바르지 않은 post 값입니다.");
        }

        if (team == null) {
            throw new IllegalArgumentException("올바르지 않은 team 값입니다.");
        }

        this.team = team;
        this.post = post;
        this.postCreatedAt = post.getContentCreatedAt();
    }
}
