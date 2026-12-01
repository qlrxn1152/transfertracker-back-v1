package com.dhoon.transfertracker.internal.teamplayer.domain;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.teamplayer.exception.InvalidTeamPlayerPlayerException;
import com.dhoon.transfertracker.internal.teamplayer.exception.InvalidTeamPlayerTeamException;
import com.dhoon.transfertracker.internal.teamplayer.exception.NationalTeamAssignmentException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Objects;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_team_player", columnNames = {"team_id", "player_id"}),
                @UniqueConstraint(name = "uk_team_player_player", columnNames = "player_id")
        }
)
public class TeamPlayer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "team_player_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    // 우선, 국가대표팀을 제외한 클럽팀만 생성가능.
    public static TeamPlayer createTeamPlayer(Team team, Player player) {
        validateTeam(team);
        validatePlayer(player);


        return new TeamPlayer(team, player);
    }

    /**
     * API-Football 선수단 동기화 결과에 따라 선수의 현재 소속팀을 갱신한다.
     */
    public void changeTeam(Team team) {
        validateTeam(team);

        if (Objects.equals(this.team.getApiFootballId(), team.getApiFootballId())) {
            return;
        }

        this.team = team;
    }




    // ==========================


    private TeamPlayer(Team team, Player player) {
        this.team = team;
        this.player = player;
    }




    private static void validateTeam(Team team) {
        if (team == null) {
            throw new InvalidTeamPlayerTeamException();
        }
        if (Boolean.TRUE.equals(team.getNational())) {
            throw new NationalTeamAssignmentException();
        }

    }

    private static void validatePlayer(Player player) {
        if (player == null) {
            throw new InvalidTeamPlayerPlayerException();
        }
    }
}
