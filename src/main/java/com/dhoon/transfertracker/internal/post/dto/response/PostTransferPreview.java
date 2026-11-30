package com.dhoon.transfertracker.internal.post.dto.response;

import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostPlayer;
import com.dhoon.transfertracker.internal.post.domain.PostTeam;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import java.util.List;
import java.util.Objects;

public record PostTransferPreview(
        String stage, PlayerSummary player, TeamSummary fromTeam, TeamSummary toTeam,
        List<PlayerSummary> relatedPlayers, List<TeamSummary> relatedTeams
) {
    public record PlayerSummary(Long playerId, String playerName, String photoUrl) {
        static PlayerSummary from(Player p) {
            return new PlayerSummary(p.getId(), p.getDisplayName(),
                    "https://media.api-sports.io/football/players/" + p.getApiFootballId() + ".png");
        }
    }

    public record TeamSummary(Long teamId, String teamName, String logoUrl) {
        static TeamSummary from(Team t) {
            return new TeamSummary(t.getId(), t.getDisplayName(),
                    "https://media.api-sports.io/football/teams/" + t.getApiFootballId() + ".png");
        }
    }

    public static PostTransferPreview from(Post post, List<PostPlayer> playerMappings, List<PostTeam> teamMappings) {
        if (!post.isTransferRelated()) return null;
        List<PlayerSummary> players = playerMappings.stream().map(PostPlayer::getPlayer)
                .map(PlayerSummary::from).distinct().toList();
        List<TeamSummary> teams = teamMappings.stream().map(PostTeam::getTeam)
                .map(TeamSummary::from).distinct().toList();
        if (players.isEmpty() && teams.isEmpty()) return null;

        PlayerSummary explicit = post.getTransferPlayerId() == null ? null : players.stream()
                .filter(p -> Objects.equals(p.playerId(), post.getTransferPlayerId())).findFirst().orElse(null);
        PlayerSummary subject = explicit != null ? explicit : players.size() == 1 ? players.getFirst() : null;
        TeamSummary origin = explicit == null ? null : findTeam(teams, post.getTransferFromTeamId());
        TeamSummary destination = explicit == null ? null : findTeam(teams, post.getTransferToTeamId());
        if (origin != null && destination != null && Objects.equals(origin.teamId(), destination.teamId())) {
            origin = null;
            destination = null;
        }
        return new PostTransferPreview(explicit == null ? null : post.getTransferStage(), subject,
                origin, destination, players, teams);
    }

    private static TeamSummary findTeam(List<TeamSummary> teams, Long id) {
        if (id == null) return null;
        return teams.stream().filter(t -> Objects.equals(t.teamId(), id)).findFirst().orElse(null);
    }
}
